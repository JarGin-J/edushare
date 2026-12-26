package com.edushare.note;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * 评论图片列自动幂等补齐：启动阶段检查 edu_note_comment / campus_post_comment 是否有 image_url，
 * 缺失时自动 ALTER TABLE 添加，避免未执行 v14 迁移 SQL 时评论图片报 500「服务器内部错误」。
 * 与 sql/db-migration-v14-comment-image.sql 口径一致；两者都幂等，重复执行安全。
 */
@Component
public class CommentImageColumnInitializer {

    private static final Logger log = LoggerFactory.getLogger(CommentImageColumnInitializer.class);

    private final DataSource dataSource;

    public CommentImageColumnInitializer(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    @PostConstruct
    public void ensureImageColumns() {
        ensureColumn("edu_note_comment");
        ensureColumn("campus_post_comment");
    }

    private void ensureColumn(String table) {
        try (Connection conn = dataSource.getConnection();
             PreparedStatement check = conn.prepareStatement(
                     "SELECT COUNT(*) FROM INFORMATION_SCHEMA.COLUMNS "
                             + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'image_url'")) {
            check.setString(1, table);
            boolean exists = false;
            int length = 0;
            try (ResultSet rs = check.executeQuery()) {
                if (rs.next() && rs.getInt(1) > 0) exists = true;
            }
            if (exists) {
                try (PreparedStatement len = conn.prepareStatement(
                        "SELECT CHARACTER_MAXIMUM_LENGTH FROM INFORMATION_SCHEMA.COLUMNS "
                                + "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = 'image_url'")) {
                    len.setString(1, table);
                    try (ResultSet rs = len.executeQuery()) {
                        if (rs.next()) length = rs.getInt(1);
                    }
                }
                if (length >= 2048) return;
            }
            String ddl = exists
                    ? "ALTER TABLE `" + table + "` MODIFY COLUMN `image_url` "
                            + "VARCHAR(2048) DEFAULT NULL COMMENT '评论图片URL(webp压缩)'"
                    : "ALTER TABLE `" + table + "` ADD COLUMN `image_url` "
                            + "VARCHAR(2048) DEFAULT NULL COMMENT '评论图片URL(webp压缩)'";
            try (Statement alter = conn.createStatement()) {
                alter.execute(ddl);
                log.info("已自动补齐/扩容评论图片列: {}.image_url", table);
            }
        } catch (Exception e) {
            log.warn("自动补齐评论图片列失败，请手动执行 sql/db-migration-v14-comment-image.sql: {}.image_url", table, e);
        }
    }
}
