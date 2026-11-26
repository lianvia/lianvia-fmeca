package com.fmeca.framework;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;

/**
 * 框架层配置占位。
 * 后续在此装配：MyBatis-Plus 行级数据域拦截器、审计 AOP、编号服务、UserFacade/DictFacade、全局异常、traceId 过滤器。
 */
@Configuration
@ComponentScan(basePackages = "com.fmeca.framework")
@MapperScan(basePackages = {"com.fmeca.framework.**.mapper", "com.fmeca.biz.**.mapper"})
public class FrameworkAutoConfiguration {
}
