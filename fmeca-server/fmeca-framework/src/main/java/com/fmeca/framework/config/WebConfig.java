package com.fmeca.framework.config;

import cn.dev33.satoken.interceptor.SaInterceptor;
import cn.dev33.satoken.stp.StpUtil;
import com.fmeca.framework.factory.FactoryInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web 配置：Sa-Token 登录校验 + 工厂上下文解析。
 */
@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {

    private final FactoryInterceptor factoryInterceptor;

    private static final String[] WHITELIST = {
            "/auth/login",
            "/auth/captcha",
            "/actuator/**",
            "/error",
            "/static/**"
    };

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new SaInterceptor(handle -> StpUtil.checkLogin()))
                .addPathPatterns("/**")
                .excludePathPatterns(WHITELIST);

        // 工厂上下文：登录校验之后执行
        registry.addInterceptor(factoryInterceptor)
                .addPathPatterns("/**")
                .excludePathPatterns(WHITELIST);
    }
}
