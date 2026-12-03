package com.fmeca.biz.analysis.rcm.validator;

import java.util.regex.Pattern;

/**
 * 弱依据判别工具（BR-6.3.1）：依据不得只写 "RPN/经验/通用模板"。
 * 剔除弱关键词与数字、标点后所剩无几（<4 字）即视为弱依据。
 * FMEA / RCM 决策 / 策略校验器共用同一口径。
 */
public final class WeakBasis {

    /** 弱依据词：命中且剔后无实质内容 → 不可作为依据 */
    private static final Pattern WEAK_WORDS =
            Pattern.compile("(?i)(rpn|经验|通用|模板|拍脑袋|大概|大约|可能|根据|依据|参考|结合)");

    /** 数字、等号、常用中英文标点 */
    private static final Pattern NOISE =
            Pattern.compile("[\\s\\d=＝:：,，。.、;；/\\\\()（）\"'“”]");

    private WeakBasis() {
    }

    /** 是否弱依据（仅凭 RPN/经验/通用模板等） */
    public static boolean isWeak(String basis) {
        String scrub = WEAK_WORDS.matcher(basis == null ? "" : basis).replaceAll("")
                .replaceAll(NOISE.pattern(), "");
        return scrub.length() < 4;
    }

    /** SOURCE_HINT 提示语 */
    public static final String SOURCE_HINT =
            "依据须写明来源（厂家要求/寿命数据/劣化趋势/P-F 间隔/运行量/试运行结果）";
}
