package com.fmeca.framework.sys.facade;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fmeca.framework.sys.domain.SysDictData;
import com.fmeca.framework.sys.mapper.SysDictDataMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
public class DictFacadeImpl implements DictFacade {

    private final SysDictDataMapper sysDictDataMapper;

    @Override
    public List<Map<String, String>> listByType(String dictType) {
        List<SysDictData> list = sysDictDataMapper.selectList(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, dictType)
                .eq(SysDictData::getStatus, "0")
                .orderByAsc(SysDictData::getSort));
        return list.stream().map(d -> {
            Map<String, String> m = new LinkedHashMap<>();
            m.put("value", d.getDictValue());
            m.put("label", d.getDictLabel());
            return m;
        }).collect(Collectors.toList());
    }

    @Override
    public String labelOf(String dictType, String value) {
        if (value == null) {
            return null;
        }
        SysDictData d = sysDictDataMapper.selectOne(new LambdaQueryWrapper<SysDictData>()
                .eq(SysDictData::getDictType, dictType)
                .eq(SysDictData::getDictValue, value)
                .last("LIMIT 1"));
        return d == null ? value : d.getDictLabel();
    }
}
