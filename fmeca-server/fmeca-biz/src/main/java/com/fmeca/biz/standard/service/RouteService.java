package com.fmeca.biz.standard.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmeca.biz.standard.entity.PtRoute;
import com.fmeca.biz.standard.entity.PtRouteItem;
import com.fmeca.biz.standard.entity.StdInspection;
import com.fmeca.biz.standard.entity.StdPatrol;
import com.fmeca.biz.standard.entity.StdSnapshot;
import com.fmeca.biz.standard.mapper.PtRouteItemMapper;
import com.fmeca.biz.standard.mapper.PtRouteMapper;
import com.fmeca.biz.standard.mapper.StdInspectionMapper;
import com.fmeca.biz.standard.mapper.StdPatrolMapper;
import com.fmeca.biz.standard.mapper.StdSnapshotMapper;
import com.fmeca.biz.standard.support.StdDocEvent;
import com.fmeca.biz.standard.support.StdDocStatus;
import com.fmeca.biz.standard.support.StdStateMachine;
import com.fmeca.biz.standard.support.SnapshotDigest;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.seq.NoGenerator;
import com.fmeca.framework.seq.SeqKey;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 巡检路线（M6-02，FR-6.9~6.11）。
 *
 * - 路线是跨设备空间序列（一个班次一人按顺序走完），标准与路线多对多；
 * - 顺序号唯一且连续：编排动作后统一重排 1..n，item_count 冗余列同步；
 * - 受控（FR-6.11，doc_type=ROUTE）：DRAFT→PENDING→PUBLISHED 同标准状态机；
 *   发布生成 std_snapshot(docType='ROUTE')，body 内嵌 items[]；发布后编排被拒，改顺序走修订；
 * - 修订：每版本一行（uk_route_ver），旧行 OBSOLETE + is_current=0，新行复制头与项。
 */
@Service
@RequiredArgsConstructor
public class RouteService {

    private static final Set<String> ITEM_TYPES = Set.of("INSPECT", "PATROL");

    private final PtRouteMapper routeMapper;
    private final PtRouteItemMapper itemMapper;
    private final StdInspectionMapper inspectionMapper;
    private final StdPatrolMapper patrolMapper;
    private final StdSnapshotMapper snapshotMapper;
    private final NoGenerator noGenerator;
    private final ObjectMapper objectMapper;

    // ---------- 查询 ----------

    public List<PtRoute> list(String status, String keyword) {
        return routeMapper.selectList(new LambdaQueryWrapper<PtRoute>()
                .eq(PtRoute::getIsCurrent, 1)
                .eq(status != null && !status.isBlank(), PtRoute::getStatus, status)
                .like(keyword != null && !keyword.isBlank(), PtRoute::getRouteName, keyword)
                .orderByAsc(PtRoute::getDocNo));
    }

    public PtRoute get(Long id) {
        PtRoute route = routeMapper.selectById(id);
        if (route == null) {
            throw new BizException("ROUTE_NOT_FOUND", "路线不存在：" + id);
        }
        return route;
    }

    /** 头 + 项（按顺序号） */
    public Map<String, Object> detail(Long id) {
        PtRoute route = get(id);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("route", route);
        out.put("items", items(route.getId()));
        return out;
    }

    public List<PtRouteItem> items(Long routeId) {
        return itemMapper.selectList(new LambdaQueryWrapper<PtRouteItem>()
                .eq(PtRouteItem::getRouteId, routeId)
                .orderByAsc(PtRouteItem::getSeqNo));
    }

    /** 某条标准被哪些路线引用（多对多反查，M6-04 影响分析复用） */
    public List<Map<String, Object>> routesOfStd(String stdDocNo) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (PtRouteItem item : itemMapper.selectList(new LambdaQueryWrapper<PtRouteItem>()
                .eq(PtRouteItem::getStdDocNo, stdDocNo))) {
            PtRoute route = routeMapper.selectById(item.getRouteId());
            if (route == null || route.getDeleted() == 1) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("docNo", route.getDocNo());
            m.put("docType", "ROUTE");
            m.put("version", route.getVersion());
            m.put("status", route.getStatus());
            m.put("routeName", route.getRouteName());
            m.put("seqNo", item.getSeqNo());
            m.put("stdType", item.getStdType());
            m.put("equipmentId", item.getEquipmentId());
            out.add(m);
        }
        return out;
    }

    // ---------- 写入 ----------

    @Audit(bizType = "ROUTE", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute create(PtRoute input) {
        validateHead(input);
        PtRoute route = new PtRoute();
        route.setRouteName(input.getRouteName().trim());
        route.setArea(input.getArea());
        route.setShiftCode(input.getShiftCode());
        route.setPostId(input.getPostId());
        route.setEstMinutes(input.getEstMinutes());
        route.setScopeDesc(input.getScopeDesc());
        route.setDocNo(noGenerator.next(SeqKey.RT, null));
        route.setVersion("1.0");
        route.setStatus(StdDocStatus.DRAFT.name());
        route.setIsCurrent(1);
        route.setItemCount(0);
        route.setRev(0);
        route.setDeleted(0);
        routeMapper.insert(route);
        AuditContext.bizNo(route.getDocNo());
        return route;
    }

    @Audit(bizType = "ROUTE", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute updateHead(Long id, PtRoute input) {
        PtRoute route = get(id);
        requireEditable(route);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        if (input.getRouteName() != null) {
            if (input.getRouteName().isBlank()) {
                throw new BizException("ROUTE_NAME_REQUIRED", "路线名称不能为空");
            }
            route.setRouteName(input.getRouteName().trim());
        }
        route.setArea(input.getArea());
        route.setShiftCode(input.getShiftCode());
        route.setPostId(input.getPostId());
        route.setEstMinutes(input.getEstMinutes());
        route.setScopeDesc(input.getScopeDesc());
        routeMapper.updateById(route);
        return route;
    }

    // ---------- 编排（FR-6.10） ----------

    /** 添加检查点：引用已发布 INSPECT/PATROL 标准，追加到末尾并重排 */
    @Audit(bizType = "ROUTE", action = "ADD_ITEM", bizIdParam = "routeId")
    @Transactional(rollbackFor = Exception.class)
    public PtRouteItem addItem(Long routeId, PtRouteItem input) {
        PtRoute route = get(routeId);
        requireEditable(route);
        if (input.getStdType() == null || !ITEM_TYPES.contains(input.getStdType().trim())) {
            throw new BizException("ROUTE_ITEM_TYPE_INVALID", "路线项必须引用 INSPECT 或 PATROL 标准");
        }
        String stdDocNo = input.getStdDocNo() == null ? "" : input.getStdDocNo().trim();
        if (stdDocNo.isBlank()) {
            throw new BizException("ROUTE_ITEM_STD_REQUIRED", "必须填写引用标准编号");
        }
        Long equipmentId = requireStd(stdDocNo, input.getStdType().trim());

        PtRouteItem item = new PtRouteItem();
        item.setRouteId(route.getId());
        item.setRouteDocNo(route.getDocNo());
        item.setRouteVersion(route.getVersion());
        item.setSeqNo(nextSeq(route.getId()));
        item.setStdDocNo(stdDocNo);
        item.setStdType(input.getStdType().trim());
        item.setEquipmentId(equipmentId);
        item.setDwellNote(input.getDwellNote());
        item.setRev(0);
        item.setDeleted(0);
        itemMapper.insert(item);
        renumber(route); // 同步重排 seq 并维护 item_count（修复：addItem 原先漏维护）
        AuditContext.bizNo(route.getDocNo());
        return item;
    }

    @Audit(bizType = "ROUTE", action = "REMOVE_ITEM", bizIdParam = "routeId")
    @Transactional(rollbackFor = Exception.class)
    public void removeItem(Long routeId, Long itemId) {
        PtRoute route = get(routeId);
        requireEditable(route);
        PtRouteItem item = itemMapper.selectById(itemId);
        if (item == null || !route.getId().equals(item.getRouteId())) {
            throw new BizException("ROUTE_ITEM_NOT_FOUND", "路线项不存在：" + itemId);
        }
        AuditContext.bizNo(route.getDocNo());
        itemMapper.deleteById(itemId);
        renumber(route);
    }

    /** 上移/下移：与相邻项交换顺序后整体重排（FR-6.10 调整顺序不改标准） */
    @Audit(bizType = "ROUTE", action = "MOVE_ITEM", bizIdParam = "routeId")
    @Transactional(rollbackFor = Exception.class)
    public List<PtRouteItem> move(Long routeId, Long itemId, String direction) {
        PtRoute route = get(routeId);
        requireEditable(route);
        List<PtRouteItem> items = items(routeId);
        if (items.size() < 2) {
            throw new BizException("ROUTE_MOVE_NOT_APPLICABLE", "仅一个检查点，无需排序");
        }
        int idx = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i).getId().equals(itemId)) { idx = i; break; }
        }
        if (idx < 0) {
            throw new BizException("ROUTE_ITEM_NOT_FOUND", "路线项不存在：" + itemId);
        }
        int target = switch (direction == null ? "" : direction.trim().toUpperCase()) {
            case "UP" -> idx - 1;
            case "DOWN" -> idx + 1;
            default -> throw new BizException("ROUTE_DIR_INVALID", "direction 只能是 UP / DOWN");
        };
        if (target < 0 || target >= items.size()) {
            throw new BizException("ROUTE_MOVE_BOUNDARY", "已到路线端点");
        }
        AuditContext.bizNo(route.getDocNo());
        PtRouteItem a = items.get(idx);
        PtRouteItem b = items.get(target);
        int aOld = a.getSeqNo();
        int bOld = b.getSeqNo();
        // 三步式交换（uk_route_seq 下直接互写撞唯一键）：a 先挪到缓冲位，
        // b 拿 a 的旧号，a 再拿 b 的旧号；renumber 兜底重排连续
        a.setSeqNo(1_000_000 + bOld);
        itemMapper.updateById(a);
        b.setSeqNo(aOld);
        itemMapper.updateById(b);
        a.setSeqNo(bOld);
        itemMapper.updateById(a);
        renumber(route);
        return items(routeId);
    }

    // ---------- 受控（FR-6.11） ----------

    @Audit(bizType = "ROUTE", action = "SUBMIT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute submit(Long id) {
        PtRoute route = get(id);
        if (route.getItemCount() == null || route.getItemCount() == 0) {
            throw new BizException("ROUTE_EMPTY", "路线无检查点，不能提交评审");
        }
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        route.setStatus(StdStateMachine.next(StdDocStatus.valueOf(route.getStatus()), StdDocEvent.SUBMIT).name());
        routeMapper.updateById(route);
        return route;
    }

    @Audit(bizType = "ROUTE", action = "REJECT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute reject(Long id, String reason) {
        PtRoute route = get(id);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        // pt_route 无备注列：退回理由经 @Audit 落审计，不改正文
        route.setStatus(StdStateMachine.next(StdDocStatus.valueOf(route.getStatus()), StdDocEvent.REJECT).name());
        routeMapper.updateById(route);
        return route;
    }

    /** RETURNED → DRAFT */
    @Audit(bizType = "ROUTE", action = "EDIT", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute edit(Long id) {
        PtRoute route = get(id);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        route.setStatus(StdStateMachine.next(StdDocStatus.valueOf(route.getStatus()), StdDocEvent.EDIT).name());
        routeMapper.updateById(route);
        return route;
    }

    /** 一键完成（M7）：DRAFT/RETURNED → PUBLISHED，跳过 PENDING；校验与快照照常 */
    @Audit(bizType = "ROUTE", action = "FINISH")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute finish(Long id) {
        PtRoute route = get(id);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        route.setStatus(StdStateMachine.next(
                StdDocStatus.valueOf(route.getStatus()), StdDocEvent.FINISH).name());
        route.setEffectiveDate(LocalDate.now());
        route.setApproverId(FactoryContext.require());
        route.setApproveDate(LocalDate.now());
        routeMapper.updateById(route);
        freeze(route);
        return route;
    }

    /** 发布：PENDING → PUBLISHED，生成 docType=ROUTE 快照（body 内嵌 items[]） */
    @Audit(bizType = "ROUTE", action = "PUBLISH", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute approve(Long id, Long approverId) {
        PtRoute route = get(id);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        route.setStatus(StdStateMachine.next(StdDocStatus.valueOf(route.getStatus()), StdDocEvent.PUBLISH).name());
        route.setEffectiveDate(LocalDate.now());
        route.setApproverId(approverId == null ? FactoryContext.require() : approverId);
        route.setApproveDate(LocalDate.now());
        routeMapper.updateById(route);
        freeze(route);
        return route;
    }

    /** 修订：PUBLISHED → 新版本 DRAFT 行（旧行 OBSOLETE + is_current=0），项复制到新行 */
    @Audit(bizType = "ROUTE", action = "REVISE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute revise(Long id) {
        PtRoute old = get(id);
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getDocNo());
        if (!StdDocStatus.PUBLISHED.name().equals(old.getStatus())) {
            throw new BizException("ROUTE_NOT_PUBLISHED", "仅已发布路线可修订：" + old.getDocNo());
        }
        String newVersion = nextVersion(old.getVersion());

        old.setStatus(StdDocStatus.OBSOLETE.name());
        old.setIsCurrent(0);
        routeMapper.updateById(old);

        PtRoute fresh = new PtRoute();
        fresh.setFactoryId(old.getFactoryId());
        fresh.setDocNo(old.getDocNo());
        fresh.setVersion(newVersion);
        fresh.setRouteName(old.getRouteName());
        fresh.setArea(old.getArea());
        fresh.setShiftCode(old.getShiftCode());
        fresh.setPostId(old.getPostId());
        fresh.setEstMinutes(old.getEstMinutes());
        fresh.setScopeDesc(old.getScopeDesc());
        fresh.setItemCount(old.getItemCount());
        fresh.setStatus(StdDocStatus.DRAFT.name());
        fresh.setIsCurrent(1);
        fresh.setRev(0);
        fresh.setDeleted(0);
        routeMapper.insert(fresh);

        for (PtRouteItem src : items(old.getId())) {
            PtRouteItem copy = new PtRouteItem();
            copy.setFactoryId(src.getFactoryId());
            copy.setRouteId(fresh.getId());
            copy.setRouteDocNo(fresh.getDocNo());
            copy.setRouteVersion(newVersion);
            copy.setSeqNo(src.getSeqNo());
            copy.setStdDocNo(src.getStdDocNo());
            copy.setStdType(src.getStdType());
            copy.setEquipmentId(src.getEquipmentId());
            copy.setDwellNote(src.getDwellNote());
            copy.setRev(0);
            copy.setDeleted(0);
            itemMapper.insert(copy);
        }
        return fresh;
    }

    @Audit(bizType = "ROUTE", action = "OBSOLETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public PtRoute obsolete(Long id) {
        PtRoute route = get(id);
        AuditContext.snapshotBefore(route);
        AuditContext.bizNo(route.getDocNo());
        route.setStatus(StdStateMachine.next(StdDocStatus.valueOf(route.getStatus()), StdDocEvent.OBSOLETE).name());
        routeMapper.updateById(route);
        return route;
    }

    // ---------- 内部 ----------

    private void validateHead(PtRoute input) {
        if (input.getRouteName() == null || input.getRouteName().isBlank()) {
            throw new BizException("ROUTE_NAME_REQUIRED", "路线名称不能为空");
        }
        if (input.getPostId() == null) {
            throw new BizException("ROUTE_POST_REQUIRED", "必须指定责任岗位");
        }
    }

    /** 编排仅 DRAFT（发布后改顺序走修订，FR-6.11） */
    private void requireEditable(PtRoute route) {
        if (!StdDocStatus.DRAFT.name().equals(route.getStatus())) {
            throw new BizException("ROUTE_NOT_EDITABLE",
                    "仅草稿可编排（当前 " + route.getStatus() + "）：发布后改顺序请走修订");
        }
    }

    /** 引用标准必须存在且已发布（当前版） */
    private Long requireStd(String docNo, String stdType) {
        if ("INSPECT".equals(stdType)) {
            List<StdInspection> rows = inspectionMapper.selectList(new LambdaQueryWrapper<StdInspection>()
                    .eq(StdInspection::getDocNo, docNo).eq(StdInspection::getIsCurrent, 1));
            if (rows.isEmpty()) {
                throw new BizException("ROUTE_STD_NOT_FOUND", "点检标准不存在或未发布：" + docNo);
            }
            if (!"PUBLISHED".equals(rows.get(0).getStatus())) {
                throw new BizException("ROUTE_STD_NOT_PUBLISHED", "点检标准未发布：" + docNo);
            }
            return rows.get(0).getEquipmentId();
        }
        if ("PATROL".equals(stdType)) {
            List<StdPatrol> rows = patrolMapper.selectList(new LambdaQueryWrapper<StdPatrol>()
                    .eq(StdPatrol::getDocNo, docNo).eq(StdPatrol::getIsCurrent, 1));
            if (rows.isEmpty()) {
                throw new BizException("ROUTE_STD_NOT_FOUND", "巡检标准不存在或未发布：" + docNo);
            }
            if (!"PUBLISHED".equals(rows.get(0).getStatus())) {
                throw new BizException("ROUTE_STD_NOT_PUBLISHED", "巡检标准未发布：" + docNo);
            }
            return rows.get(0).getEquipmentId();
        }
        throw new BizException("ROUTE_ITEM_TYPE_INVALID", "路线项必须引用 INSPECT 或 PATROL 标准");
    }

    private int nextSeq(Long routeId) {
        List<PtRouteItem> items = items(routeId);
        return items.isEmpty() ? 1 : items.get(items.size() - 1).getSeqNo() + 1;
    }

    /** 顺序号重排 1..n（唯一且连续），维护 item_count */
    private void renumber(PtRoute route) {
        List<PtRouteItem> items = items(route.getId());
        for (int i = 0; i < items.size(); i++) {
            PtRouteItem item = items.get(i);
            if (item.getSeqNo() != i + 1) {
                item.setSeqNo(i + 1);
                itemMapper.updateById(item);
            }
        }
        route.setItemCount(items.size());
        routeMapper.updateById(route);
    }

    /** 路线快照：schema 与 M4 同口径，body 内嵌 items[]（02 §4.6.1） */
    private void freeze(PtRoute route) {
        Map<String, Object> snap = new LinkedHashMap<>();
        snap.put("schema", "std-snapshot/1.0");
        snap.put("docNo", route.getDocNo());
        snap.put("docType", "ROUTE");
        snap.put("version", route.getVersion());
        snap.put("factoryId", route.getFactoryId());
        snap.put("effectiveDate", route.getEffectiveDate() == null ? null : route.getEffectiveDate().toString());
        Map<String, Object> equipment = new LinkedHashMap<>();
        equipment.put("equipmentId", 0);
        equipment.put("componentId", null);
        snap.put("equipment", equipment);
        snap.put("body", items(route.getId()).stream().map(this::asMap).toList());
        snap.put("trace", Map.of());
        snap.put("refSnapshot", Map.of());
        snap.put("head", asMap(route));

        String checksum;
        try {
            String baseJson = SnapshotDigest.writeJson(objectMapper, snap);
            checksum = SnapshotDigest.sha256(SnapshotDigest.canonical(objectMapper,
                    objectMapper.readValue(baseJson, Map.class)));
        } catch (JsonProcessingException e) {
            throw new BizException("JSON_SERIALIZE_FAILED", "路线快照序列化失败");
        }
        snap.put("checksum", "sha256:" + checksum);

        StdSnapshot entity = new StdSnapshot();
        entity.setDocNo(route.getDocNo());
        entity.setDocType("ROUTE");
        entity.setVersion(route.getVersion());
        entity.setSnapshotJson(SnapshotDigest.writeJson(objectMapper, snap));
        entity.setCriteriaVersion("SOD-1.0");
        entity.setThresholdVersion("1.0");
        entity.setChecksum(checksum);
        // 路线不走发布批次：0=非批次发布（列 NOT NULL 无默认，约定值）
        entity.setReleaseBatchId(0L);
        entity.setApprovedBy(route.getApproverId() == null ? 0L : route.getApproverId());
        entity.setApprovedAt(LocalDateTime.now());
        entity.setEffectiveDate(route.getEffectiveDate());
        entity.setRev(0);
        entity.setDeleted(0);
        snapshotMapper.insert(entity);
    }

    private Map<String, Object> asMap(Object entity) {
        return objectMapper.convertValue(entity, Map.class);
    }

    private String nextVersion(String current) {
        try {
            double v = Double.parseDouble(current);
            return String.format("%.1f", v + 1.0);
        } catch (NumberFormatException e) {
            return current + ".1";
        }
    }
}
