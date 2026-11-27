package com.fmeca.framework.sys.facade;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.framework.factory.FactoryContext;
import com.fmeca.framework.sys.domain.SysDictData;
import com.fmeca.framework.sys.domain.SysDictFactory;
import com.fmeca.framework.sys.mapper.SysDictDataMapper;
import com.fmeca.framework.sys.mapper.SysDictFactoryMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 字典门面实现（M0-08）。
 *
 * 优先级：工厂级 sys_dict_factory 覆盖 → 全局 sys_dict_data。
 * 缓存：Caffeine（key=工厂id+字典类型），刷新接口调用 {@link #refresh()} 清空。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DictFacadeImpl implements DictFacade {

    /** Caffeine 缓存名 */
    public static final String CACHE = "fmeca:dict";

    private final SysDictDataMapper dictDataMapper;
    private final SysDictFactoryMapper dictFactoryMapper;
    private final CacheManager cacheManager;

    @Override
    @Cacheable(value = CACHE, key = "T(com.fmeca.framework.factory.FactoryContext).get() + ':' + #dictType")
    public List<Map<String, String>> listByType(String dictType) {
        List<SysDictData> global = dictDataMapper.selectList(
                new LambdaQueryWrapper<SysDictData>()
                        .eq(SysDictData::getDictType, dictType)
                        .eq(SysDictData::getStatus, "0")
                        .orderByAsc(SysDictData::getSort));

        Long factoryId = FactoryContext.get();
        Map<String, SysDictFactory> override = new LinkedHashMap<>();
        if (factoryId != null) {
            List<SysDictFactory> rows = dictFactoryMapper.selectList(
                    new LambdaQueryWrapper<SysDictFactory>()
                            .eq(SysDictFactory::getFactoryId, factoryId)
                            .eq(SysDictFactory::getDictType, dictType)
                            .eq(SysDictFactory::getEnabled, 1)
                            .eq(SysDictFactory::getDeleted, 0));
            rows.forEach(r -> override.put(r.getItemValue(), r));
        }

        List<Map<String, String>> merged = new ArrayList<>();
        for (SysDictData g : global) {
            SysDictFactory o = override.get(g.getDictValue());
            String label = (o != null && o.getItemLabel() != null) ? o.getItemLabel() : g.getDictLabel();
            Map<String, String> row = new LinkedHashMap<>();
            row.put("value", g.getDictValue());
            row.put("label", label);
            merged.add(row);
        }
        override.forEach((value, o) -> {
            boolean exists = merged.stream().anyMatch(r -> value.equals(r.get("value")));
            if (!exists) {
                Map<String, String> row = new LinkedHashMap<>();
                row.put("value", value);
                row.put("label", o.getItemLabel());
                merged.add(row);
            }
        });
        return merged;
    }

    @Override
    public String labelOf(String dictType, String value) {
        if (value == null) {
            return null;
        }
        for (Map<String, String> row : listByType(dictType)) {
            if (value.equals(row.get("value"))) {
                return row.get("label");
            }
        }
        return value;
    }

    /** 清空字典缓存（刷新接口调用） */
    public void refresh() {
        org.springframework.cache.Cache cache = cacheManager.getCache(CACHE);
        if (cache != null) {
            cache.clear();
        }
        log.info("字典缓存已刷新");
    }
}
