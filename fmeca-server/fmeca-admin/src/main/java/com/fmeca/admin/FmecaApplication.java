package com.fmeca.admin;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 唯一启动类。
 * 其它模块（common / framework / biz）均无 main 方法——这是 M0-01 的验收红线。
 */
@SpringBootApplication(scanBasePackages = "com.fmeca")
public class FmecaApplication {

    public static void main(String[] args) {
        SpringApplication.run(FmecaApplication.class, args);
    }
}
