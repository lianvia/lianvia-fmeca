package com.fmeca.biz.analysis.rcm.entity;

import java.util.List;

/**
 * RCM 反查视图（FR-4.8）：来源 FMEA 摘要 + 下游策略/任务计数。
 *
 * @param rcmId          RCM 决策 ID
 * @param rcmNo          RCM 编号
 * @param status         RCM 状态
 * @param fmId           来源 FMEA ID
 * @param fmNo           来源 FMEA 编号
 * @param fmStatus       来源 FMEA 状态
 * @param failureMode    失效模式快照
 * @param funcStd        功能/性能标准快照
 * @param d              源 FMEA 的探测度（隐蔽功能 D≥8 校验依据）
 * @param strategyCount  下游策略条数
 * @param strategies     下游策略编号列表
 * @param taskCount      下游任务条数（task_nos 回填）
 */
public record RcmTraceView(Long rcmId, String rcmNo, String status,
                           Long fmId, String fmNo, String fmStatus,
                           String failureMode, String funcStd, Integer d,
                           long strategyCount, List<String> strategies, long taskCount) {
}
