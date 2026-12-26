package com.edushare.app;

import java.time.ZoneId;
import java.util.TimeZone;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 智学汇（EduShare）后端启动类。
 * 扫描 com.edushare 下所有模块组件；Mapper 仅精确扫描各模块 mapper 包，
 * 避免把 Service 等业务接口误注册为 MyBatis Mapper。
 */
@SpringBootApplication(scanBasePackages = "com.edushare")
@EnableAsync
@EnableScheduling
@MapperScan({
        "com.edushare.system.mapper",
        "com.edushare.course.mapper",
        "com.edushare.learningpass.mapper",
        "com.edushare.note.mapper",
        "com.edushare.file.mapper",
        "com.edushare.ai.mapper",
        "com.edushare.knowledge.mapper",
        "com.edushare.storage.mapper",
        "com.edushare.notification.mapper"
})
public class EduShareApplication {

    public static void main(String[] args) {
        // 服务器 JVM 时区可能为 UTC：统一为北京时间，保证所有 LocalDateTime.now() 与 JSON 时间字段 +8 展示
        TimeZone.setDefault(TimeZone.getTimeZone(ZoneId.of("Asia/Shanghai")));
        SpringApplication.run(EduShareApplication.class, args);
    }
}
