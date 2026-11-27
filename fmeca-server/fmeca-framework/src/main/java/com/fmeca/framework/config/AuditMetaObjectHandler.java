package com.fmeca.framework.config;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import cn.dev33.satoken.stp.StpUtil;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 公共字段自动填充：create_by/create_time/update_by/update_time。
 * 直接从 Sa-Token 会话取当前用户名，避免经由 UserFacade → Mapper → SqlSessionFactory 形成循环依赖。
 */
@Component
public class AuditMetaObjectHandler implements MetaObjectHandler {

    private static final String SESSION_USERNAME = "username";

    @Override
    public void insertFill(MetaObject metaObject) {
        String operator = currentOperator();
        LocalDateTime now = LocalDateTime.now();
        strictInsertFill(metaObject, "createBy", String.class, operator);
        strictInsertFill(metaObject, "createTime", LocalDateTime.class, now);
        strictInsertFill(metaObject, "updateBy", String.class, operator);
        strictInsertFill(metaObject, "updateTime", LocalDateTime.class, now);
    }

    @Override
    public void updateFill(MetaObject metaObject) {
        strictUpdateFill(metaObject, "updateBy", String.class, currentOperator());
        strictUpdateFill(metaObject, "updateTime", LocalDateTime.class, LocalDateTime.now());
    }

    private String currentOperator() {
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
}
