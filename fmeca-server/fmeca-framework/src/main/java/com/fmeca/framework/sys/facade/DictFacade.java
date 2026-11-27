package com.fmeca.framework.sys.facade;

import java.util.List;
import java.util.Map;

/**
 * 字典门面：业务层通过此接口取字典短码对应的中文标签。
 * 数据库存短码（如 Y/N/TBC/VFY/NA），展示时转中文。
 */
public interface DictFacade {

    /**
     * 取某字典类型的全部键值对（短码 → 中文标签）。
     * @param dictType 字典类型，如 criticality
     * @return 有序列表，每项含 value/dictLabel
     */
    List<Map<String, String>> listByType(String dictType);

    /** 短码 → 中文标签（取不到返回原值） */
    String labelOf(String dictType, String value);

    /** 刷新字典缓存（后台覆盖变更后调用） */
    void refresh();
}
