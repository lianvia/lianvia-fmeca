package com.fmeca.framework.factory;

import cn.dev33.satoken.stp.StpUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fmeca.common.api.Result;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.List;

/**
 * 工厂上下文拦截器（M0-05）。
 * 规则：
 * 1) 未登录请求直接放行，由 Sa-Token 拦截器负责 401；
 * 2) 请求头 X-Factory-Id 优先，其次取会话中上次选择，最后取用户第一个授权工厂；
 * 3) 请求头指定的工厂若无授权 → 403（防越权切厂）。
 */
@Component
@RequiredArgsConstructor
public class FactoryInterceptor implements HandlerInterceptor {

    public static final String HEADER = "X-Factory-Id";
    public static final String SESSION_KEY = "currentFactory";

    private final SysUserFactoryMapper userFactoryMapper;
    private final ObjectMapper objectMapper;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        Long userId = currentUserId();
        if (userId == null) {
            return true;
        }
        List<Long> allowed = userFactoryMapper.selectFactoryIds(userId);
        if (allowed.isEmpty()) {
            // 已登录但没有任何工厂授权：给明确的 403，避免落到业务层后抛 500「系统异常」
            writeForbidden(response, "当前用户未授权任何工厂，请联系管理员分配");
            return false;
        }
        String header = request.getHeader(HEADER);

        Long chosen;
        if (header != null && !header.isBlank()) {
            try {
                chosen = Long.valueOf(header.trim());
            } catch (NumberFormatException e) {
                writeForbidden(response, "X-Factory-Id 非法：" + header);
                return false;
            }
            if (!allowed.contains(chosen)) {
                writeForbidden(response, "无权访问工厂：" + chosen);
                return false;
            }
        } else {
            Object sessionValue = StpUtil.getSession().get(SESSION_KEY);
            if (sessionValue != null) {
                long stored = Long.parseLong(sessionValue.toString());
                chosen = allowed.contains(stored) ? stored : (allowed.isEmpty() ? null : allowed.get(0));
            } else {
                chosen = allowed.isEmpty() ? null : allowed.get(0);
            }
            if (chosen != null) {
                StpUtil.getSession().set(SESSION_KEY, chosen);
            }
        }

        FactoryContext.set(chosen);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
        FactoryContext.clear();
    }

    private Long currentUserId() {
        try {
            Object loginId = StpUtil.getLoginIdDefaultNull();
            return loginId == null ? null : Long.valueOf(loginId.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private void writeForbidden(HttpServletResponse response, String msg) throws Exception {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(objectMapper.writeValueAsString(Result.error("NO_FACTORY_ACCESS", msg)));
    }
}
