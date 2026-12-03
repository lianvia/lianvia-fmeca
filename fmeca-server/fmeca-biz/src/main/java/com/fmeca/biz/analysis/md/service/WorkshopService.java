package com.fmeca.biz.analysis.md.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import com.fmeca.common.exception.BizException;
import com.fmeca.framework.audit.Audit;
import com.fmeca.framework.audit.AuditContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 产线 / 系统 / 工位三级树（M1-01）。
 *
 * - node_level：1 产线、2 系统、3 工位；父级层级必须正好小 1；
 * - 产线码同时是设备/部件编号的产线前缀（NoGenerator 的 scopeCode），必须字母开头、
 *   仅 A-Z0-9、长度 2~8（评审决策 D5：禁止数字开头，避免与纯数字流水混淆）；
 * - 停用：节点子树下存在未停用设备时禁止停用，提示设备数量；
 * - 本类不含任何 factory_id 条件，隔离由 TenantLineInnerInterceptor 统一注入。
 */
@Service
@RequiredArgsConstructor
public class WorkshopService {

    /** 产线码：与前端校验规则保持一致（字母开头，A-Z0-9，2~8 位；评审决策 D5） */
    public static final String LINE_CODE_REGEX = "^[A-Z][A-Z0-9]{1,7}$";
    /** 系统/工位编码：同样只允许大写字母数字与 - _ */
    public static final String NODE_CODE_REGEX = "^[A-Z0-9][A-Z0-9_-]{0,31}$";

    private static final Pattern LINE_CODE = Pattern.compile(LINE_CODE_REGEX);
    private static final Pattern NODE_CODE = Pattern.compile(NODE_CODE_REGEX);

    private final WorkshopMapper workshopMapper;
    private final EquipmentMapper equipmentMapper;

    /** 平铺列表；nodeLevel / parentId / keyword 均可选 */
    public List<Workshop> list(Integer nodeLevel, Long parentId, String keyword) {
        LambdaQueryWrapper<Workshop> qw = new LambdaQueryWrapper<>();
        if (nodeLevel != null) {
            qw.eq(Workshop::getNodeLevel, nodeLevel);
        }
        if (parentId != null) {
            qw.eq(Workshop::getParentId, parentId);
        }
        if (keyword != null && !keyword.isBlank()) {
            String k = keyword.trim();
            qw.and(w -> w.like(Workshop::getNodeName, k).or().like(Workshop::getNodeCode, k));
        }
        qw.orderByAsc(Workshop::getNodeLevel, Workshop::getSortNo, Workshop::getId);
        return workshopMapper.selectList(qw);
    }

    /** 树形结构：产线 → 系统 → 工位 */
    public List<Workshop> tree() {
        List<Workshop> all = workshopMapper.selectList(new LambdaQueryWrapper<Workshop>()
                .orderByAsc(Workshop::getSortNo, Workshop::getId));
        Map<Long, Workshop> byId = new HashMap<>();
        all.forEach(w -> byId.put(w.getId(), w));

        List<Workshop> roots = new ArrayList<>();
        for (Workshop node : all) {
            Long parentId = node.getParentId();
            Workshop parent = parentId == null ? null : byId.get(parentId);
            if (parent == null) {
                roots.add(node);
                continue;
            }
            if (parent.getChildren() == null) {
                parent.setChildren(new ArrayList<>());
            }
            parent.getChildren().add(node);
        }
        roots.sort(nodeOrder());
        return roots;
    }

    /** 产线下拉：onlyEnabled=true 时只返回启用产线（供设备/部件登记选择） */
    public List<Workshop> lines(boolean onlyEnabled) {
        LambdaQueryWrapper<Workshop> qw = new LambdaQueryWrapper<Workshop>()
                .eq(Workshop::getNodeLevel, 1);
        if (onlyEnabled) {
            qw.eq(Workshop::getEnabled, 1);
        }
        qw.orderByAsc(Workshop::getSortNo, Workshop::getId);
        return workshopMapper.selectList(qw);
    }

    public Workshop get(Long id) {
        Workshop ws = workshopMapper.selectById(id);
        if (ws == null) {
            throw new BizException("WORKSHOP_NOT_FOUND", "节点不存在：" + id);
        }
        return ws;
    }

    @Audit(bizType = "WORKSHOP", action = "CREATE")
    @Transactional(rollbackFor = Exception.class)
    public Workshop create(Workshop input) {
        int level = input.getNodeLevel() == null ? 0 : input.getNodeLevel();
        if (level < 1 || level > 3) {
            throw new BizException("WORKSHOP_LEVEL_INVALID", "节点层级只能是 1产线 / 2系统 / 3工位");
        }
        String code = normalizeCode(input.getNodeCode(), level);
        String name = requireName(input.getNodeName());
        long parentId = resolveParentId(level, input.getParentId());
        int sortNo = input.getSortNo() == null ? 0 : input.getSortNo();

        Workshop exists = workshopMapper.selectByCodeIncludingDeleted(code);
        if (exists != null) {
            // 唯一键不含 deleted：软删行仍占着编码，这里复活并覆盖为新属性
            if (!isDeleted(exists)) {
                throw new BizException("WORKSHOP_CODE_DUPLICATE", "节点编码已存在：" + code);
            }
            workshopMapper.revive(exists.getId(), parentId, level, name, sortNo, currentUserId());
            AuditContext.bizNo(code);
            return get(exists.getId());
        }

        Workshop ws = new Workshop();
        ws.setParentId(parentId);
        ws.setNodeLevel(level);
        ws.setNodeCode(code);
        ws.setNodeName(name);
        ws.setSortNo(sortNo);
        ws.setEnabled(1);
        ws.setRev(0);
        ws.setDeleted(0);
        workshopMapper.insert(ws);
        AuditContext.bizNo(code);
        return ws;
    }

    /** 只允许改名称与排序；编码/层级/父级不可改（编码是编号前缀，层级决定树结构） */
    @Audit(bizType = "WORKSHOP", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Workshop update(Long id, Workshop input) {
        Workshop old = get(id);
        if (input.getNodeCode() != null && !input.getNodeCode().isBlank()
                && !input.getNodeCode().trim().equals(old.getNodeCode())) {
            throw new BizException("WORKSHOP_CODE_IMMUTABLE", "节点编码不允许修改（已是编号前缀或历史引用）：" + old.getNodeCode());
        }
        if (input.getNodeLevel() != null && !input.getNodeLevel().equals(old.getNodeLevel())) {
            throw new BizException("WORKSHOP_LEVEL_IMMUTABLE", "节点层级不允许修改");
        }
        if (input.getParentId() != null && !input.getParentId().equals(old.getParentId())) {
            throw new BizException("WORKSHOP_PARENT_IMMUTABLE", "不允许调整上级节点，请删除后重建");
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getNodeCode());
        old.setNodeName(requireName(input.getNodeName()));
        if (input.getSortNo() != null) {
            old.setSortNo(input.getSortNo());
        }
        workshopMapper.updateById(old);
        return old;
    }

    /**
     * 启停节点。停用前置校验：子树下存在未停用设备则拒绝并提示设备数量。
     * 产线停用后其编号序列冻结（NoGenerator 取号会被 LineGuard 拒绝）。
     */
    @Audit(bizType = "WORKSHOP", action = "UPDATE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public Workshop changeEnabled(Long id, boolean enabled) {
        Workshop old = get(id);
        int target = enabled ? 1 : 0;
        if (old.getEnabled() != null && old.getEnabled() == target) {
            return old;
        }
        if (!enabled) {
            long eqCount = countActiveEquipment(subtreeIds(id));
            if (eqCount > 0) {
                throw new BizException("WORKSHOP_HAS_EQUIPMENT",
                        label(old) + "[" + old.getNodeCode() + "] 下存在 " + eqCount
                                + " 台在用设备，请先停用或转移设备后再停用该节点");
            }
        } else if (old.getParentId() != null && old.getParentId() != 0L) {
            Workshop parent = get(old.getParentId());
            if (parent.getEnabled() == null || parent.getEnabled() == 0) {
                throw new BizException("WORKSHOP_PARENT_DISABLED",
                        "上级节点[" + parent.getNodeCode() + "]已停用，请先启用上级");
            }
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getNodeCode());

        Workshop upd = new Workshop();
        upd.setId(id);
        upd.setEnabled(target);
        upd.setRev(old.getRev());
        workshopMapper.updateById(upd);

        old.setEnabled(target);
        return old;
    }

    @Audit(bizType = "WORKSHOP", action = "DELETE", bizIdParam = "id")
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        Workshop old = get(id);
        Long children = workshopMapper.selectCount(new LambdaQueryWrapper<Workshop>()
                .eq(Workshop::getParentId, id));
        if (children != null && children > 0) {
            throw new BizException("WORKSHOP_HAS_CHILDREN", "存在 " + children + " 个下级节点，请先删除下级");
        }
        long eqCount = countActiveEquipment(Set.of(id));
        if (eqCount > 0) {
            throw new BizException("WORKSHOP_HAS_EQUIPMENT",
                    label(old) + "[" + old.getNodeCode() + "] 下存在 " + eqCount + " 台在用设备，不能删除");
        }
        AuditContext.snapshotBefore(old);
        AuditContext.bizNo(old.getNodeCode());
        workshopMapper.deleteById(id);
    }

    // ------------------------------------------------------------------

    private long resolveParentId(int level, Long parentId) {
        if (level == 1) {
            if (parentId != null && parentId != 0L) {
                throw new BizException("WORKSHOP_PARENT_INVALID", "产线不能挂在其它节点下");
            }
            return 0L;
        }
        if (parentId == null || parentId == 0L) {
            throw new BizException("WORKSHOP_PARENT_REQUIRED", (level == 2 ? "系统" : "工位") + "必须选择上级节点");
        }
        Workshop parent = workshopMapper.selectById(parentId);
        if (parent == null) {
            throw new BizException("WORKSHOP_PARENT_NOT_FOUND", "上级节点不存在：" + parentId);
        }
        if (parent.getNodeLevel() == null || parent.getNodeLevel() != level - 1) {
            throw new BizException("WORKSHOP_PARENT_LEVEL_INVALID",
                    "上级节点层级不匹配：当前节点层级 " + level + "，上级层级 " + parent.getNodeLevel());
        }
        if (parent.getEnabled() != null && parent.getEnabled() == 0) {
            throw new BizException("WORKSHOP_PARENT_DISABLED", "上级节点[" + parent.getNodeCode() + "]已停用");
        }
        return parentId;
    }

    private String normalizeCode(String raw, int level) {
        String code = raw == null ? "" : raw.trim().toUpperCase();
        if (code.isEmpty()) {
            throw new BizException("WORKSHOP_CODE_REQUIRED", "节点编码不能为空");
        }
        boolean ok = level == 1 ? LINE_CODE.matcher(code).matches() : NODE_CODE.matcher(code).matches();
        if (!ok) {
            throw new BizException("WORKSHOP_CODE_INVALID", level == 1
                    ? "产线码必须以字母开头，只允许大写字母与数字，长度 2~8（如 PK1）"
                    : "节点编码只允许大写字母、数字、- 和 _，长度不超过 32");
        }
        return code;
    }

    private String requireName(String raw) {
        String name = raw == null ? "" : raw.trim();
        if (name.isEmpty()) {
            throw new BizException("WORKSHOP_NAME_REQUIRED", "节点名称不能为空");
        }
        if (name.length() > 100) {
            throw new BizException("WORKSHOP_NAME_TOO_LONG", "节点名称不能超过 100 字");
        }
        return name;
    }

    /** 含自身的子树节点 id */
    public Set<Long> treeIds(Long rootId) {
        return subtreeIds(rootId);
    }

    /**
     * 取工位所属产线的编码（设备/部件编号前缀）。
     * 校验：必须是三级节点（工位）、未停用；产线停用由 NoGenerator 的 LineGuard 拦截。
     */
    public String lineCodeOfStation(Long workshopId) {
        Workshop station = get(workshopId);
        if (station.getNodeLevel() == null || station.getNodeLevel() != 3) {
            throw new BizException("WORKSHOP_NOT_STATION", "只能挂在工位（三级节点）下，当前层级："
                    + station.getNodeLevel());
        }
        if (station.getEnabled() != null && station.getEnabled() == 0) {
            throw new BizException("WORKSHOP_DISABLED", "工位已停用，不能新增数据：" + station.getNodeCode());
        }
        Workshop system = get(station.getParentId());
        Workshop line = get(system.getParentId());
        if (line.getNodeLevel() == null || line.getNodeLevel() != 1) {
            throw new BizException("WORKSHOP_TREE_BROKEN", "工位的上级链路不是 工位→系统→产线，请先修复树结构");
        }
        return line.getNodeCode();
    }

    /** 含自身的子树节点 id */
    private Set<Long> subtreeIds(Long rootId) {
        List<Workshop> all = workshopMapper.selectList(new LambdaQueryWrapper<Workshop>());
        Map<Long, List<Long>> childrenMap = new HashMap<>();
        for (Workshop w : all) {
            childrenMap.computeIfAbsent(w.getParentId(), k -> new ArrayList<>()).add(w.getId());
        }
        Set<Long> result = new LinkedHashSet<>();
        Deque<Long> queue = new ArrayDeque<>();
        queue.add(rootId);
        while (!queue.isEmpty()) {
            Long cur = queue.poll();
            if (!result.add(cur)) {
                continue;
            }
            List<Long> children = childrenMap.get(cur);
            if (children != null) {
                queue.addAll(children);
            }
        }
        return result;
    }

    /** 统计未停用设备（status=DISABLED 视为已停用，不阻塞节点停用） */
    private long countActiveEquipment(Set<Long> workshopIds) {
        if (workshopIds == null || workshopIds.isEmpty()) {
            return 0L;
        }
        Long count = equipmentMapper.selectCount(new LambdaQueryWrapper<Equipment>()
                .in(Equipment::getWorkshopId, workshopIds)
                .ne(Equipment::getStatus, "DISABLED"));
        return count == null ? 0L : count;
    }

    private boolean isDeleted(Workshop ws) {
        return ws.getDeleted() != null && ws.getDeleted() != 0;
    }

    private String label(Workshop ws) {
        return switch (ws.getNodeLevel() == null ? 0 : ws.getNodeLevel()) {
            case 1 -> "产线";
            case 2 -> "系统";
            default -> "工位";
        };
    }

    private Long currentUserId() {
        try {
            Object id = cn.dev33.satoken.stp.StpUtil.getLoginIdDefaultNull();
            return id == null ? 0L : Long.valueOf(id.toString());
        } catch (Exception e) {
            return 0L;
        }
    }

    private Comparator<Workshop> nodeOrder() {
        return Comparator
                .comparing((Workshop w) -> w.getSortNo() == null ? 0 : w.getSortNo())
                .thenComparing(w -> w.getId() == null ? 0L : w.getId());
    }
}
