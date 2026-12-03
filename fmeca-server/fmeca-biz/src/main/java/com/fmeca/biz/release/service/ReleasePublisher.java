package com.fmeca.biz.release.service;

/**
 * 发布执行器（M4-05 实现）：发布批次门禁通过后冻结快照并切换标准版本。
 * 通过接口注入避免发布服务与批次服务循环依赖。
 */
public interface ReleasePublisher {

    /** 发布批次内的全部标准文档，生成快照并置 PUBLISHED */
    void publish(Long batchId, Long approverId);
}
