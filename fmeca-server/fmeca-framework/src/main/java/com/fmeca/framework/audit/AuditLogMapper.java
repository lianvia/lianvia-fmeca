package com.fmeca.framework.audit;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 审计日志写入（sys_audit_log）。
 * 刻意只提供 INSERT：审计表不允许 UPDATE / DELETE，
 * 从 Mapper 层就掐掉入口（归档由后续定时任务负责）。
 */
@Mapper
public interface AuditLogMapper {

    @Insert("INSERT INTO sys_audit_log"
            + "(factory_id, biz_type, biz_id, biz_no, action, before_json, after_json, operator_id, operator_role, ip) "
            + "VALUES(#{factoryId}, #{bizType}, #{bizId}, #{bizNo}, #{action}, #{beforeJson}, #{afterJson}, "
            + "#{operatorId}, #{operatorRole}, #{ip})")
    int insert(@Param("factoryId") Long factoryId,
               @Param("bizType") String bizType,
               @Param("bizId") Long bizId,
               @Param("bizNo") String bizNo,
               @Param("action") String action,
               @Param("beforeJson") String beforeJson,
               @Param("afterJson") String afterJson,
               @Param("operatorId") Long operatorId,
               @Param("operatorRole") String operatorRole,
               @Param("ip") String ip);
}
