package com.fmeca.framework.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * /actuator/** 仅内网可访问（M0-09）。
 * 私有化部署场景下应用端口可能被映射出去，健康检查只允许回环与私网来源，
 * 其余来源直接 403，避免暴露运行态细节。
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class ActuatorAccessFilter extends OncePerRequestFilter {

    private static final String ACTUATOR_PREFIX = "/actuator";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String uri = request.getRequestURI();
        if (isActuatorPath(uri) && !isInternal(request.getRemoteAddr())) {
            log.warn("拒绝外部访问 actuator: uri={}, ip={}", uri, request.getRemoteAddr());
            response.sendError(HttpStatus.FORBIDDEN.value(), "Forbidden");
            return;
        }
        chain.doFilter(request, response);
    }

    private boolean isActuatorPath(String uri) {
        return uri.equals(ACTUATOR_PREFIX) || uri.startsWith(ACTUATOR_PREFIX + "/");
    }

    /** 回环 + 私网网段（127/8、10/8、172.16/12、192.168/16、169.254/16、fc00::/7、fe80::/10） */
    static boolean isInternal(String ip) {
        if (ip == null || ip.isBlank()) {
            return false;
        }
        String v = ip.trim();
        int zone = v.indexOf('%');
        if (zone > 0) {
            v = v.substring(0, zone);
        }
        // IPv4-mapped IPv6，如 ::ffff:192.168.1.5
        if (v.regionMatches(true, 0, "::ffff:", 0, 7)) {
            v = v.substring(7);
        }
        if (v.contains(":")) {
            return "::1".equals(v) || "0:0:0:0:0:0:0:1".equals(v)
                    || v.regionMatches(true, 0, "fc", 0, 2)
                    || v.regionMatches(true, 0, "fd", 0, 2)
                    || v.regionMatches(true, 0, "fe80", 0, 4);
        }
        String[] parts = v.split("\\.");
        if (parts.length != 4) {
            return false;
        }
        int a;
        int b;
        try {
            a = Integer.parseInt(parts[0]);
            b = Integer.parseInt(parts[1]);
        } catch (NumberFormatException e) {
            return false;
        }
        return a == 127 || a == 10
                || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168)
                || (a == 169 && b == 254);
    }
}
