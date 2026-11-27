package com.fmeca.framework.config;

import cn.dev33.satoken.stp.StpUtil;
import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 公共字段自动填充。
 * 兼容两套命名：
 * - sys_* 平台表：create_by / create_time / update_by / update_time（字符串）
 * - 业务表：created_by / created_at / updated_by / updated_at（数值 + 时间）
 * 直接从 Sa-Token 会话取，避免经由 Facade → Mapper → SqlSessionFactory 形成循环依赖。
 */
@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    private static final String SESSION_USERNAME = "username";

    @Override
    public void insertFill(MetaObject metaObject) {
        String operator = currentUsername();
        Long operatorId = currentUserId();
        LocalDateTime now = LocalDateTime.now();

        // 平台表命名
        strictInsertFill(metaObject, "createBy", String.class, operator);
        strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updateBy", String.class, operator);
        strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);

        // 业务表命名
        strictInsertFill(metaObject, "createdBy", Long.class, operatorId);
        strictInsertFill(metaObject, "createdAt", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updatedBy", Long.class, operatorId);
        strictInsertFill(metaObject, "updatedAt", LocalDateTime.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        String operator = currentUsername();
        Long operatorId = currentUserId();
        LocalDateTime now = LocalDateTime.now();

        strictUpdateFill(metaObject, "updateBy", String.class, operator);
        strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, now);
        strictUpdateFill(metaObject, "updatedBy", Long.class, operatorId);
        strictUpdateFill(metaObject, "updatedAt", LocalDateTime.class, now);
    }

    private String currentUsername() {
        try {
            Object name = StpUtil.getSession().get(SESSION_USERNAME);
            if (name != null) {
                return name.toString();
            }
            Object loginId = StpUtil.getLoginIdDefaultNull();
            return loginId == null ? "system" : loginId.toString();
        } catch (Exception e) {
            return "system";
        }
    }

    private Long currentUserId() {
        try {
            Object loginId = StpUtil.getLoginIdDefaultNull();
            return loginId == null ? 0L : Long.valueOf(loginId.toString());
        } catch (Exception e) {
            return 0L;
        }
    }
}
