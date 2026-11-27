package com.fmeca.framework.audit;

import cn.dev33.satoken.stp.StpUtil;
import com.fmeca.framework.factory.FactoryContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Map;

/**
 * 审计切面（M0-07）。
 * 业务成功后写一条 sys_audit_log；before_json / after_json 只包含变化字段。
 * 审计写入失败只记 ERROR 日志，不回滚业务（本系统无合规签署要求，可用性优先）。
 */
@Slf4j
@Aspect
@Component
@RequiredArgsConstructor
public class AuditAspect {

    private final AuditLogMapper auditLogMapper;
    private final AuditRoleMapper auditRoleMapper;

    @Around("@annotation(audit)")
    public Object around(ProceedingJoinPoint pjp, Audit audit) throws Throwable {
        Object result;
        try {
            result = pjp.proceed();
        } catch (Throwable t) {
            AuditContext.clear();
            throw t;
        }

        try {
            writeLog(audit, pjp, result);
        } catch (Exception e) {
            log.error("写审计日志失败：bizType={}, action={}", audit.bizType(), audit.action(), e);
        } finally {
            AuditContext.clear();
        }
        return result;
    }

    private void writeLog(Audit audit, ProceedingJoinPoint pjp, Object result) {
        Map<String, Object> before = AuditContext.getBefore();
        Map<String, Object> after = AuditContext.getAfter() != null
                ? AuditContext.getAfter()
                : AuditSupport.toMap(result);

        // changedKeys 为 null 表示新增（无 before），此时整条 after 都要记
        Map<String, Object> changedKeys = AuditSupport.diff(before, after);
        Map<String, Object> beforePart = changedKeys == null ? before : AuditSupport.pick(before, changedKeys);
        Map<String, Object> afterPart = changedKeys == null ? after : changedKeys;

        Long operatorId = currentUserId();
        auditLogMapper.insert(
                FactoryContext.get() == null ? 0L : FactoryContext.get(),
                audit.bizType(),
                resolveBizId(audit, pjp, result),
                resolveBizNo(audit, pjp),
                audit.action(),
                AuditSupport.toJson(beforePart),
                AuditSupport.toJson(afterPart),
                operatorId,
                roleKeys(operatorId),
                clientIp()
        );
    }

    private Long resolveBizId(Audit audit, ProceedingJoinPoint pjp, Object result) {
        if (!audit.bizIdParam().isEmpty()) {
            Object v = paramByName(pjp, audit.bizIdParam());
            Long id = asLong(v);
            if (id != null) {
                return id;
            }
        }
        if (result instanceof Map<?, ?> m) {
            Long id = asLong(m.get("id"));
            if (id != null) {
                return id;
            }
        }
        // 新增场景：方法返回实体，取 getId()
        if (result != null) {
            try {
                Object id = result.getClass().getMethod("getId").invoke(result);
                Long v = asLong(id);
                if (v != null) {
                    return v;
                }
            } catch (ReflectiveOperationException ignored) {
                // 实体无 getId() 时忽略
            }
        }
        // 兜底：审计表 biz_id 非空，无法确定主键时记 0
        log.warn("无法解析 bizId：bizType={}, action={}", audit.bizType(), audit.action());
        return 0L;
    }

    private String resolveBizNo(Audit audit, ProceedingJoinPoint pjp) {
        if (AuditContext.getBizNo() != null) {
            return AuditContext.getBizNo();
        }
        if (audit.bizNoParam().isEmpty()) {
            return null;
        }
        Object v = paramByName(pjp, audit.bizNoParam());
        return v == null ? null : String.valueOf(v);
    }

    private Object paramByName(ProceedingJoinPoint pjp, String name) {
        MethodSignature signature = (MethodSignature) pjp.getSignature();
        String[] names = signature.getParameterNames();
        if (names == null) {
            log.warn("无法解析方法参数名，请在编译时开启 -parameters（{}）", signature.getName());
            return null;
        }
        Object[] args = pjp.getArgs();
        for (int i = 0; i < names.length; i++) {
            if (name.equals(names[i])) {
                return args[i];
            }
        }
        return null;
    }

    private Long asLong(Object v) {
        if (v == null) {
            return null;
        }
        if (v instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.valueOf(v.toString());
        } catch (NumberFormatException e) {
            return null;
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

    private String roleKeys(Long userId) {
        if (userId == null || userId == 0L) {
            return null;
        }
        try {
            List<String> keys = auditRoleMapper.selectRoleKeys(userId);
            return keys == null || keys.isEmpty() ? null : String.join(",", keys);
        } catch (Exception e) {
            log.warn("查询角色失败，审计角色留空: userId={}", userId, e);
            return null;
        }
    }

    private String clientIp() {
        ServletRequestAttributes attrs =
                (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attrs == null) {
            return null;
        }
        HttpServletRequest request = attrs.getRequest();
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            return AuditSupport.truncateText(forwarded.split(",")[0].trim());
        }
        return request.getRemoteAddr();
    }
}
