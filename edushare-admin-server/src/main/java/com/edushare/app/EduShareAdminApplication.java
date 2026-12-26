package com.edushare.app;

import java.time.ZoneId;
import java.util.TimeZone;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * 智学汇 B 端管理后台独立后端启动类。
 * 保留原 com.edushare.* 包结构，扫描全部复用类；仅扫描 B 端需要的 Mapper 包。
 */
@SpringBootApplication(scanBasePackages = "com.edushare")
@MapperScan({
        "com.edushare.system.mapper",
        "com.edushare.note.mapper",
        "com.edushare.notification.mapper",
        "com.edushare.app.mapper"
})
public class EduShareAdminApplication {

    public static void main(String[] args) {
        // 服务器 JVM 可能为 UTC：统一为北京时间，保证 B 端系统消息与操作日志时间 +8 展示
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")));
        SpringApplication.run(EduShareAdminApplication.class, args);
    }

    /** 管理员登录密码校验使用 BCrypt（与 C 端 sys_user 密码加密方式一致）。 */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
