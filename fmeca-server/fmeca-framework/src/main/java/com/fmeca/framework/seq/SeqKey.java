package com.fmeca.framework.seq;

import lombok.Getter;

/**
 * 编号类型配置：seqKey → 前缀 / 位数 / 作用域。
 * 规则见 docs/02 §1.6：只有 EQ、CMP 带产线码，其余为厂内全局序列。
 */
@Getter
public enum SeqKey {

    EQ("EQ", 3, SeqMode.LINE),
    CMP("CMP", 3, SeqMode.LINE),

    FM("FM", 3, SeqMode.GLOBAL),
    RCM("RCM", 3, SeqMode.GLOBAL),
    ST("ST", 3, SeqMode.GLOBAL),
    SP("SP", 3, SeqMode.GLOBAL),
    PT("PT", 3, SeqMode.GLOBAL),
    RT("RT", 3, SeqMode.GLOBAL),
    LUB("LUB", 3, SeqMode.GLOBAL),
    PM("PM", 3, SeqMode.GLOBAL),
    SOP("SOP", 3, SeqMode.GLOBAL),

    /** M4 受控发布：发布批次 B-001 / 问题 IS-001 / 影响分析待复核 RV-001 */
    BATCH("B", 3, SeqMode.GLOBAL),
    ISSUE("IS", 3, SeqMode.GLOBAL),
    RV("RV", 3, SeqMode.GLOBAL),

    /** M6 闭环：试运行记录 TR-001 */
    TR("TR", 3, SeqMode.GLOBAL);

    private final String prefix;
    private final int width;
    private final SeqMode mode;

    SeqKey(String prefix, int width, SeqMode mode) {
        this.prefix = prefix;
        this.width = width;
        this.mode = mode;
    }
}
