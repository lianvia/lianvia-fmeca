package com.fmeca.biz.exchange.support;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.fmeca.biz.analysis.fm.entity.FmRecord;
import com.fmeca.biz.analysis.fm.mapper.FmRecordMapper;
import com.fmeca.biz.analysis.md.entity.Component;
import com.fmeca.biz.analysis.md.entity.Equipment;
import com.fmeca.biz.analysis.md.entity.MdSystem;
import com.fmeca.biz.analysis.md.entity.Post;
import com.fmeca.biz.analysis.md.entity.Workshop;
import com.fmeca.biz.analysis.md.mapper.ComponentMapper;
import com.fmeca.biz.analysis.md.mapper.EquipmentMapper;
import com.fmeca.biz.analysis.md.mapper.MdSystemMapper;
import com.fmeca.biz.analysis.md.mapper.PostMapper;
import com.fmeca.biz.analysis.md.mapper.WorkshopMapper;
import com.fmeca.framework.sys.domain.SysUser;
import com.fmeca.framework.sys.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 导入引用缓存（M5-01）：一次性把本厂参照数据载入内存，
 * 单次导入全程复用（C7：单厂 ≤500 设备，量小）；租户拦截器自动限定 factory_id。
 */
@Service
@RequiredArgsConstructor
public class ImportRefs {

    private final WorkshopMapper workshopMapper;
    private final MdSystemMapper systemMapper;
    private final PostMapper postMapper;
    private final SysUserMapper userMapper;
    private final EquipmentMapper equipmentMapper;
    private final ComponentMapper componentMapper;
    private final FmRecordMapper fmRecordMapper;

    /** 工位/产线节点名 → 实体（同名多节点时由调用方报"不唯一"） */
    public Map<String, List<Workshop>> workshopsByName() {
        return group(workshopMapper.selectList(new QueryWrapper<>()), Workshop::getNodeName);
    }

    public Map<String, Long> userIdsByNick() {
        Map<String, Long> m = new HashMap<>();
        for (SysUser u : userMapper.selectList(new QueryWrapper<>())) {
            if (u.getNickName() != null && !u.getNickName().isBlank()) {
                m.putIfAbsent(u.getNickName().trim(), u.getUserId());
            }
        }
        return m;
    }

    public Map<String, Long> postIdsByName() {
        Map<String, Long> m = new HashMap<>();
        for (Post p : postMapper.selectList(new QueryWrapper<>())) {
            if (p.getPostName() != null && !p.getPostName().isBlank()) {
                m.putIfAbsent(p.getPostName().trim(), p.getId());
            }
        }
        return m;
    }

    public Map<String, MdSystem> systemsByName() {
        Map<String, MdSystem> m = new HashMap<>();
        for (MdSystem s : systemMapper.selectList(new QueryWrapper<>())) {
            if (s.getSysName() != null && !s.getSysName().isBlank()) {
                m.putIfAbsent(s.getSysName().trim(), s);
            }
        }
        return m;
    }

    public Map<String, Equipment> equipmentByNo() {
        Map<String, Equipment> m = new HashMap<>();
        for (Equipment e : equipmentMapper.selectList(new QueryWrapper<>())) {
            m.put(e.getEqNo(), e);
        }
        return m;
    }

    public Map<String, Component> componentByNo() {
        Map<String, Component> m = new HashMap<>();
        for (Component c : componentMapper.selectList(new QueryWrapper<>())) {
            m.put(c.getCmpNo(), c);
        }
        return m;
    }

    public Map<String, FmRecord> fmByNo() {
        Map<String, FmRecord> m = new HashMap<>();
        for (FmRecord f : fmRecordMapper.selectList(new QueryWrapper<>())) {
            m.put(f.getFmNo(), f);
        }
        return m;
    }

    private static <T> Map<String, List<T>> group(List<T> list, Function<T, String> key) {
        Map<String, List<T>> m = new HashMap<>();
        for (T t : list) {
            String k = key.apply(t);
            if (k != null && !k.isBlank()) {
                m.computeIfAbsent(k.trim(), x -> new java.util.ArrayList<>()).add(t);
            }
        }
        return m;
    }
}
