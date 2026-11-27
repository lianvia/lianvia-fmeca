package com.fmeca.framework.config;

import com.baomidou.mybatisplus.annotation.DbType;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.PaginationInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.TenantLineInnerInterceptor;
import com.baomidou.mybatisplus.extension.plugins.handler.TenantLineHandler;
import com.fmeca.framework.factory.FactoryContext;
import net.sf.jsqlparser.expression.Expression;
import net.sf.jsqlparser.expression.LongValue;
import org.apache.ibatis.annotations.Mapper;
import org.mybatis.spring.annotation.MapperScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * MyBatis-Plus 配置。
 *
 * 【工厂数据域约定（M0-05）】
 * - 业务表一律带 factory_id，由 TenantLineInnerInterceptor 自动注入，业务代码不要手写该条件；
 * - 全局表（sys_* / sod_* / tpl_* / md_factory / flyway 历史）不参与隔离；
 * - 严禁在业务代码里用 @InterceptorIgnore 绕过隔离；
 *   只有"跨厂汇总报表"接口允许使用，且必须在方法上写明注释说明用途与范围。
 */
@Configuration
@EnableCaching
@MapperScan(basePackages = "com.fmeca", annotationClass = Mapper.class)
public class MybatisPlusConfig {

    @Bean
    public MybatisPlusInterceptor mybatisPlusInterceptor() {
        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
        // 租户（工厂）拦截器必须在分页之前
        interceptor.addInnerInterceptor(tenantLineInnerInterceptor());
        // 乐观锁：实体上的 @Version 字段（rev）
        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
        interceptor.addInnerInterceptor(new PaginationInnerInterceptor(DbType.MYSQL));
        return interceptor;
    }

    @Bean
    public TenantLineInnerInterceptor tenantLineInnerInterceptor() {
        return new TenantLineInnerInterceptor(new TenantLineHandler() {
            @Override
            public Expression getTenantId() {
                return new LongValue(FactoryContext.require());
            }

            @Override
            public String getTenantIdColumn() {
                return "factory_id";
            }

            @Override
            public boolean ignoreTable(String tableName) {
                String t = tableName.toLowerCase();
                return t.startsWith("sys_")
                        || t.startsWith("sod_")
                        || t.startsWith("tpl_")
                        || "md_factory".equals(t)
                        || "flyway_schema_history".equals(t);
            }
        });
    }
}
