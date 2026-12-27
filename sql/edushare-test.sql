/*
 Navicat Premium Dump SQL

 Source Server         : 腾讯云
 Source Server Type    : MySQL
 Source Server Version : 80030 (8.0.30-cynos-3.1.19.002)
 Source Host           : gz-cynosdbmysql-grp-rga267pt.sql.tencentcdb.com:23946
 Source Schema         : edushare-test

 Target Server Type    : MySQL
 Target Server Version : 80030 (8.0.30-cynos-3.1.19.002)
 File Encoding         : 65001

 Date: 27/12/2026 15:19:37
*/

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ----------------------------
-- Table structure for ai_analysis_task
-- ----------------------------
DROP TABLE IF EXISTS `ai_analysis_task`;
CREATE TABLE `ai_analysis_task`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `task_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '唯一任务标识',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `note_version` int NOT NULL COMMENT '笔记版本',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'WAITING' COMMENT '状态：WAITING / PROCESSING / SUCCESS / FAILED',
  `retry_count` int NOT NULL DEFAULT 0 COMMENT '重试次数',
  `error_msg` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `last_run_at` datetime NULL DEFAULT NULL COMMENT '最后执行时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_task_key`(`task_key` ASC) USING BTREE,
  INDEX `idx_task_status`(`status` ASC) USING BTREE,
  INDEX `idx_task_note_version`(`note_id` ASC, `note_version` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 分析异步任务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_api_key
-- ----------------------------
DROP TABLE IF EXISTS `ai_api_key`;
CREATE TABLE `ai_api_key`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `provider` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '服务商标识：deepseek/doubao/qwen 等',
  `api_key` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '明文密钥（仅在数据库存储，接口只返回脱敏串）',
  `base_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'API 地址',
  `model_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '模型名称',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_ai_api_key_provider`(`provider` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'AI 服务商密钥配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_chat_message
-- ----------------------------
DROP TABLE IF EXISTS `ai_chat_message`;
CREATE TABLE `ai_chat_message`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `session_id` bigint NOT NULL COMMENT '会话 ID',
  `role` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '角色：USER / ASSISTANT',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '消息内容',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_chat_msg_session`(`session_id` ASC, `created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 47 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 对话记录' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_chat_session
-- ----------------------------
DROP TABLE IF EXISTS `ai_chat_session`;
CREATE TABLE `ai_chat_session`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `context_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'NOTE' COMMENT '上下文：NOTE 笔记 / KNOWLEDGE 知识点 / COURSE 课程 / PERSONAL 个人学习',
  `context_id` bigint NULL DEFAULT NULL COMMENT '上下文对象 ID',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '会话标题',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_chat_session_user`(`user_id` ASC, `updated_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 学习对话会话' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_content_record
-- ----------------------------
DROP TABLE IF EXISTS `ai_content_record`;
CREATE TABLE `ai_content_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '生成用户 ID（智学汇用户）',
  `scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景：NOTE_ANALYZE/AI_CHAT/REPORT_DIAGNOSIS/COURSE_NOTE_SUMMARY',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '归纳标题（笔记名/课程名/问题摘要）',
  `content_summary` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT 'AI 生成内容摘要（截取，控制长度）',
  `model_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '生成模型（留痕）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_scene`(`user_id` ASC, `scene` ASC, `created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 29 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI生成内容用户维度记录表（按用户归纳展示）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_course_insight
-- ----------------------------
DROP TABLE IF EXISTS `ai_course_insight`;
CREATE TABLE `ai_course_insight`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `offering_id` bigint NOT NULL COMMENT '开课实例 ID',
  `participant_count` int NOT NULL DEFAULT 0 COMMENT '参与人数',
  `note_count` int NOT NULL DEFAULT 0 COMMENT '分析笔记数量',
  `effective_sample_count` int NOT NULL DEFAULT 0,
  `feedback_count` int NOT NULL DEFAULT 0,
  `data_source` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PUBLIC_NOTES',
  `result_json` json NULL COMMENT '匿名化分析结果',
  `generated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '生成时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_insight_offering`(`offering_id` ASC, `generated_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程群体分析表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_generated_content
-- ----------------------------
DROP TABLE IF EXISTS `ai_generated_content`;
CREATE TABLE `ai_generated_content`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `content_key` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '内容指纹（场景+上下文+问题的哈希，唯一）',
  `scene` varchar(32) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '场景：NOTE_ANALYZE / AI_CHAT / REPORT_DIAGNOSIS',
  `content_json` json NULL COMMENT 'AI 生成内容（结构化结果/回答/诊断）',
  `model_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '生成模型名称（留痕）',
  `model_version` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '生成模型版本（留痕）',
  `hit_count` int NOT NULL DEFAULT 0 COMMENT '命中复用次数（用于统计省下的 token）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '首次生成时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '最近命中时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_content_key`(`content_key` ASC) USING BTREE,
  INDEX `idx_scene`(`scene` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI生成内容缓存表（按内容指纹去重，减少重复token消耗）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_knowledge_evaluation
-- ----------------------------
DROP TABLE IF EXISTS `ai_knowledge_evaluation`;
CREATE TABLE `ai_knowledge_evaluation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `evaluation_id` bigint NOT NULL COMMENT '分析记录 ID',
  `knowledge_point_id` bigint NULL DEFAULT NULL COMMENT '知识点 ID',
  `knowledge_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '知识点名称（模型返回、待匹配）',
  `coverage_score` decimal(5, 2) NULL DEFAULT NULL COMMENT '覆盖程度',
  `evidence` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '证据内容',
  `confidence` decimal(5, 2) NULL DEFAULT NULL COMMENT '置信度',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_ke_eval`(`evaluation_id` ASC) USING BTREE,
  INDEX `idx_ke_kp`(`knowledge_point_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 知识点分析表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for ai_note_evaluation
-- ----------------------------
DROP TABLE IF EXISTS `ai_note_evaluation`;
CREATE TABLE `ai_note_evaluation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `note_version` int NOT NULL COMMENT '笔记版本',
  `completeness_score` decimal(5, 2) NULL DEFAULT NULL COMMENT '完整度',
  `accuracy_score` decimal(5, 2) NULL DEFAULT NULL COMMENT '准确性评价',
  `logic_score` decimal(5, 2) NULL DEFAULT NULL COMMENT '逻辑评价',
  `result_json` json NULL COMMENT '分析详情（结构化 JSON）',
  `model_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型名称',
  `model_version` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模型版本',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'SUCCESS' COMMENT '分析状态',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '分析时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_eval_note`(`note_id` ASC, `note_version` ASC) USING BTREE,
  INDEX `idx_eval_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 5 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = 'AI 笔记分析表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for app_landing_config
-- ----------------------------
DROP TABLE IF EXISTS `app_landing_config`;
CREATE TABLE `app_landing_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键：app_landing',
  `app_name` varchar(128) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT 'App 名称',
  `tagline` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '宣传语',
  `intro` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT 'App 介绍',
  `developer_team` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '开发团队',
  `web_url` varchar(512) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '进入网页版入口地址',
  `screenshots_json` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '应用截图 JSON 数组：[{\"url\":\"图片地址或objectKey\",\"tagline\":\"宣传语\"}]',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '最后更新管理员 ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_app_landing_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'App 宣传页（落地页）配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for app_release
-- ----------------------------
DROP TABLE IF EXISTS `app_release`;
CREATE TABLE `app_release`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `version_code` int NOT NULL COMMENT '版本号（整数，Android versionCode）',
  `version_name` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '版本名，如 1.2.0',
  `release_notes` text CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL COMMENT '本次更新内容（每行一条）',
  `download_url` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '下载地址（外部直链 URL，或上传 APK 后保存的 objectKey）',
  `file_size` bigint NULL DEFAULT NULL COMMENT 'APK 字节数',
  `force_update` tinyint NOT NULL DEFAULT 0 COMMENT '是否强制更新：1 是 / 0 否',
  `is_current` tinyint NOT NULL DEFAULT 0 COMMENT '是否当前对外发布版本：1 是 / 0 否',
  `published_at` datetime NULL DEFAULT NULL COMMENT '发布时间',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_app_release_code`(`version_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'App 版本发布与更新日志' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for app_splash_config
-- ----------------------------
DROP TABLE IF EXISTS `app_splash_config`;
CREATE TABLE `app_splash_config`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `config_key` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL COMMENT '配置键：splash_image',
  `image_url` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '开屏图访问 URL（COS 签名地址或直链）',
  `enabled` tinyint NOT NULL DEFAULT 1 COMMENT '1 启用 / 0 停用',
  `remark` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL DEFAULT NULL COMMENT '备注',
  `updated_by` bigint NULL DEFAULT NULL COMMENT '最后更新管理员ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_app_splash_key`(`config_key` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_unicode_ci COMMENT = 'App开屏图配置' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for campus_post
-- ----------------------------
DROP TABLE IF EXISTS `campus_post`;
CREATE TABLE `campus_post`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '发帖用户ID',
  `school_id` bigint NOT NULL COMMENT '发帖用户认证学校ID（发布时取 certSchoolId）',
  `content` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '帖子正文，最多 2000 字',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '帖子标题',
  `image_urls` json NULL COMMENT '图片URL列表，JSON 数组字符串',
  `visibility` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'SCHOOL' COMMENT 'SCHOOL=本校可见 ALL=全校园可见',
  `audit_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态：PENDING/APPROVED/REJECTED',
  `like_count` int NULL DEFAULT 0 COMMENT '点赞数（本轮仅预留，不接入点赞）',
  `comment_count` int NULL DEFAULT 0 COMMENT '评论数（本轮仅预留，不接入评论）',
  `created_at` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_school`(`created_at` ASC, `school_id` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 114 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '校园圈帖子表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for campus_post_comment
-- ----------------------------
DROP TABLE IF EXISTS `campus_post_comment`;
CREATE TABLE `campus_post_comment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '评论ID',
  `post_id` bigint NOT NULL COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '评论用户ID',
  `parent_id` bigint NULL DEFAULT NULL COMMENT '父评论ID，顶层评论为NULL',
  `content` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '评论内容',
  `deleted` int NULL DEFAULT 0 COMMENT '是否删除：0否 1是',
  `created_at` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '评论时间',
  `image_url` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '评论图片URL(webp压缩)',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_post`(`post_id` ASC, `created_at` ASC) USING BTREE,
  INDEX `idx_parent`(`parent_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '校园圈帖子评论表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for campus_post_like
-- ----------------------------
DROP TABLE IF EXISTS `campus_post_like`;
CREATE TABLE `campus_post_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `post_id` bigint NOT NULL COMMENT '帖子ID',
  `user_id` bigint NOT NULL COMMENT '点赞用户ID',
  `created_at` datetime NULL DEFAULT CURRENT_TIMESTAMP COMMENT '点赞时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_post_user`(`post_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_post`(`post_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 24 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '校园圈帖子点赞表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_course
-- ----------------------------
DROP TABLE IF EXISTS `edu_course`;
CREATE TABLE `edu_course`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `course_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '课程名称',
  `course_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '课程编号',
  `school_id` bigint NULL DEFAULT NULL,
  `source_platform` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'MANUAL',
  `source_course_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '课程简介',
  `cover_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '课程介绍图 URL（COS/本地存储）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_edu_course_code`(`course_code` ASC) USING BTREE,
  INDEX `idx_edu_course_name`(`course_name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 111 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程主体表（通用课程）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_course_chapter
-- ----------------------------
DROP TABLE IF EXISTS `edu_course_chapter`;
CREATE TABLE `edu_course_chapter`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `offering_id` bigint NOT NULL COMMENT '开课实例 ID',
  `chapter_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '章节名称',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '排序',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_chapter_offering`(`offering_id` ASC, `sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 12 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程章节表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_course_member
-- ----------------------------
DROP TABLE IF EXISTS `edu_course_member`;
CREATE TABLE `edu_course_member`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `offering_id` bigint NOT NULL COMMENT '开课实例 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `join_source` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'MANUAL' COMMENT '加入来源：LEARNING_PASS_MATCH / MANUAL',
  `joined_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '加入时间',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '成员状态：1 正常 2 已退出',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_member_offering_user`(`offering_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_member_user`(`user_id` ASC, `status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 55 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程成员表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_course_offering
-- ----------------------------
DROP TABLE IF EXISTS `edu_course_offering`;
CREATE TABLE `edu_course_offering`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `course_id` bigint NOT NULL COMMENT '课程主体 ID',
  `school_id` bigint NULL DEFAULT NULL COMMENT '学校 ID',
  `semester` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '学期',
  `teacher_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '教师名称',
  `class_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '教学班编号',
  `source` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT 'MANUAL' COMMENT '来源：LEARNING_PASS / MANUAL',
  `source_course_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL,
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1 正常 2 已归档',
  `cover_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '开课实例介绍图 URL（覆盖课程主体默认图）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_offering_match`(`school_id` ASC, `semester` ASC, `course_id` ASC, `class_code` ASC) USING BTREE,
  INDEX `idx_offering_course`(`course_id` ASC) USING BTREE,
  INDEX `idx_offering_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 111 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '开课实例表（某校某学期具体课程）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_favorite_grant
-- ----------------------------
DROP TABLE IF EXISTS `edu_favorite_grant`;
CREATE TABLE `edu_favorite_grant`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `favorite_id` bigint NOT NULL COMMENT '收藏夹 ID',
  `user_id` bigint NOT NULL COMMENT '被授权用户 ID',
  `permission` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'VIEW' COMMENT '权限：VIEW 仅查看 / EDIT 可编辑',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '授权时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_fav_grant`(`favorite_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_grant_user`(`user_id` ASC, `favorite_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 1 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '收藏夹共享授权（指定用户 + 权限）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_favorite_item
-- ----------------------------
DROP TABLE IF EXISTS `edu_favorite_item`;
CREATE TABLE `edu_favorite_item`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `favorite_id` bigint NOT NULL COMMENT '收藏夹 ID',
  `item_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '条目类型：KNOWLEDGE 知识内容 / FILE 外部文件',
  `item_id` bigint NOT NULL COMMENT '条目 ID（知识内容 ID 或文件 ID）',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '条目标题快照',
  `pinned` tinyint NOT NULL DEFAULT 0 COMMENT '收藏夹内置顶：0 否 / 1 是',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '收藏夹内排序',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '收藏时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_fav_item`(`favorite_id` ASC, `item_type` ASC, `item_id` ASC) USING BTREE,
  INDEX `idx_fav_item_fav`(`favorite_id` ASC, `pinned` ASC, `sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '收藏夹条目（知识内容/外部文件，含收藏夹内置顶）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_knowledge_content
-- ----------------------------
DROP TABLE IF EXISTS `edu_knowledge_content`;
CREATE TABLE `edu_knowledge_content`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '知识内容标题',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '结构化知识内容',
  `source_note_id` bigint NULL DEFAULT NULL COMMENT '来源笔记 ID',
  `source_file_id` bigint NULL DEFAULT NULL COMMENT '来源文件 ID',
  `contributor_id` bigint NULL DEFAULT NULL COMMENT '贡献者 / 上传者 ID',
  `course_id` bigint NULL DEFAULT NULL COMMENT '关联课程主体 ID',
  `offering_id` bigint NULL DEFAULT NULL COMMENT '关联开课实例 ID',
  `chapter_id` bigint NULL DEFAULT NULL COMMENT '关联章节 ID',
  `knowledge_point_id` bigint NULL DEFAULT NULL COMMENT '关联知识点 ID',
  `file_type` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件类型分类',
  `audit_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'APPROVED' COMMENT '审核状态',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'ACTIVE' COMMENT '状态：ACTIVE / FROZEN / REMOVED（合规下架）',
  `pin_global` tinyint NOT NULL DEFAULT 0 COMMENT '知识库全局置顶：0 否 / 1 是',
  `pin_course` tinyint NOT NULL DEFAULT 0 COMMENT '课程内置顶：0 否 / 1 是',
  `version` int NOT NULL DEFAULT 1 COMMENT '内容版本',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_kc_course`(`course_id` ASC, `chapter_id` ASC) USING BTREE,
  INDEX `idx_kc_offering`(`offering_id` ASC) USING BTREE,
  INDEX `idx_kc_kp`(`knowledge_point_id` ASC) USING BTREE,
  INDEX `idx_kc_status`(`status` ASC, `audit_status` ASC) USING BTREE,
  INDEX `idx_kc_title`(`title` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '长期知识内容表（不因学期/归档/退课自动删除）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_knowledge_content_version
-- ----------------------------
DROP TABLE IF EXISTS `edu_knowledge_content_version`;
CREATE TABLE `edu_knowledge_content_version`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `content_id` bigint NOT NULL COMMENT '知识内容 ID',
  `version` int NOT NULL COMMENT '内容版本号',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '该版本标题',
  `content_snapshot` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '该版本内容快照',
  `source_note_version` int NULL DEFAULT NULL COMMENT '来源笔记版本号',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '版本创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_kc_version`(`content_id` ASC, `version` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 8 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '知识内容版本历史（原笔记删除后仍保留）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_knowledge_favorite
-- ----------------------------
DROP TABLE IF EXISTS `edu_knowledge_favorite`;
CREATE TABLE `edu_knowledge_favorite`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '创建者用户 ID',
  `name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '收藏夹名称',
  `description` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '简介',
  `visibility` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PRIVATE' COMMENT '可见性：PRIVATE 私有 / PUBLIC 公共共享 / SHARED 指定用户共享',
  `is_default` tinyint NOT NULL DEFAULT 0 COMMENT '是否默认收藏夹：1 是（不可删除/改名） 0 否',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '收藏夹排序（越小越靠前）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_fav_user`(`user_id` ASC, `sort_order` ASC) USING BTREE,
  INDEX `idx_fav_vis`(`visibility` ASC, `user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '知识收藏夹（合集，私有/公共共享/指定用户共享）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_knowledge_point
-- ----------------------------
DROP TABLE IF EXISTS `edu_knowledge_point`;
CREATE TABLE `edu_knowledge_point`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `course_id` bigint NULL DEFAULT NULL COMMENT '课程主体 ID',
  `parent_id` bigint NULL DEFAULT NULL COMMENT '父知识点 ID',
  `knowledge_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '知识点名称',
  `description` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '描述',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_kp_course`(`course_id` ASC) USING BTREE,
  INDEX `idx_kp_parent`(`parent_id` ASC) USING BTREE,
  INDEX `idx_kp_name`(`knowledge_name` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 23 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '知识点表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_knowledge_relation
-- ----------------------------
DROP TABLE IF EXISTS `edu_knowledge_relation`;
CREATE TABLE `edu_knowledge_relation`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `from_kp_id` bigint NOT NULL COMMENT '源知识点 ID',
  `to_kp_id` bigint NOT NULL COMMENT '目标知识点 ID',
  `relation` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '关系类型',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_kp_relation`(`from_kp_id` ASC, `to_kp_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '知识点关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_material
-- ----------------------------
DROP TABLE IF EXISTS `edu_material`;
CREATE TABLE `edu_material`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `offering_id` bigint NOT NULL COMMENT '开课实例 ID',
  `uploader_id` bigint NOT NULL COMMENT '上传者',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `file_id` bigint NULL DEFAULT NULL COMMENT '文件 ID',
  `visibility` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PRIVATE' COMMENT '私有或共享',
  `audit_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PENDING' COMMENT '审核状态',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_material_offering`(`offering_id` ASC, `visibility` ASC, `audit_status` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学习资料表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_material_knowledge
-- ----------------------------
DROP TABLE IF EXISTS `edu_material_knowledge`;
CREATE TABLE `edu_material_knowledge`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `material_id` bigint NOT NULL COMMENT '资料 ID',
  `knowledge_point_id` bigint NOT NULL COMMENT '知识点 ID',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_material_kp`(`material_id` ASC, `knowledge_point_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '资料-知识点关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note
-- ----------------------------
DROP TABLE IF EXISTS `edu_note`;
CREATE TABLE `edu_note`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `offering_id` bigint NULL DEFAULT NULL COMMENT '开课实例ID（COURSE时必填，OTHER时为空）',
  `course_id` bigint NULL DEFAULT NULL,
  `user_id` bigint NOT NULL COMMENT '上传者',
  `scope_type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'COURSE',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '标题',
  `content` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '文本内容',
  `topics` text CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL,
  `visibility` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PRIVATE' COMMENT 'PRIVATE 私有 / SHARED 共享',
  `audit_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PENDING' COMMENT '审核状态：PENDING / APPROVED / REJECTED',
  `knowledge_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'NONE' COMMENT '知识库状态：NONE / IN_LIBRARY / REMOVED',
  `current_version` int NOT NULL DEFAULT 1 COMMENT '当前版本',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 1 是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_note_offering`(`offering_id` ASC, `visibility` ASC, `audit_status` ASC) USING BTREE,
  INDEX `idx_note_user`(`user_id` ASC, `deleted` ASC) USING BTREE,
  INDEX `idx_note_title`(`title` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 118 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_comment
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_comment`;
CREATE TABLE `edu_note_comment`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `user_id` bigint NOT NULL COMMENT '评论者',
  `content` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '评论内容',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `image_url` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '评论图片URL(webp压缩)',
  `parent_id` bigint NULL DEFAULT NULL,
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_comment_note`(`note_id` ASC, `created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 19 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记评论表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_favorite
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_favorite`;
CREATE TABLE `edu_note_favorite`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `mastered_status` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'NONE' COMMENT '掌握状态：NONE/MASTERED/UNMASTERED',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_note_favorite`(`note_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_favorite_user`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 15 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记收藏表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_knowledge
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_knowledge`;
CREATE TABLE `edu_note_knowledge`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `knowledge_point_id` bigint NOT NULL COMMENT '知识点 ID',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_note_kp`(`note_id` ASC, `knowledge_point_id` ASC) USING BTREE,
  INDEX `idx_note_kp_kp`(`knowledge_point_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 16 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记-知识点关联表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_like
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_like`;
CREATE TABLE `edu_note_like`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_note_like`(`note_id` ASC, `user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 33 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记点赞表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_mastery
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_mastery`;
CREATE TABLE `edu_note_mastery`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '学生用户 ID',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `knowledge_point_id` bigint NOT NULL DEFAULT 0 COMMENT '知识点 ID（0 表示笔记整体掌握，非具体知识点）',
  `mastery_level` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'UNSTUDIED' COMMENT '掌握程度：UNSTUDIED/LEARNING/BASIC/MASTERED/DOUBT',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_mastery_user_note_kp`(`user_id` ASC, `note_id` ASC, `knowledge_point_id` ASC) USING BTREE,
  INDEX `idx_mastery_kp`(`knowledge_point_id` ASC, `mastery_level` ASC) USING BTREE,
  INDEX `idx_mastery_note`(`note_id` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户学习掌握记录（独立于收藏）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_version
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_version`;
CREATE TABLE `edu_note_version`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记 ID',
  `version` int NOT NULL COMMENT '版本号',
  `content_snapshot` longtext CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL COMMENT '内容快照',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_note_version`(`note_id` ASC, `version` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 34 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记版本表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_note_watch
-- ----------------------------
DROP TABLE IF EXISTS `edu_note_watch`;
CREATE TABLE `edu_note_watch`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `note_id` bigint NOT NULL COMMENT '笔记ID',
  `user_id` bigint NOT NULL COMMENT '插眼用户ID',
  `created_at` datetime NULL DEFAULT NULL COMMENT '插眼时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_note_user`(`note_id` ASC, `user_id` ASC) USING BTREE,
  INDEX `idx_user`(`user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '笔记插眼（评论订阅）表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_notification
-- ----------------------------
DROP TABLE IF EXISTS `edu_notification`;
CREATE TABLE `edu_notification`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '接收者ID',
  `note_id` bigint NULL DEFAULT NULL COMMENT '笔记ID',
  `comment_id` bigint NULL DEFAULT NULL COMMENT '触发评论ID（PUBLISH 类型为空）',
  `actor_id` bigint NULL DEFAULT NULL COMMENT '触发者ID（评论者 / 发布者）',
  `comment_content` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '评论内容摘要（PUBLISH 类型为空）',
  `type` varchar(16) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'COMMENT' COMMENT '通知类型：COMMENT 插眼评论 / PUBLISH 关注发布',
  `is_read` int NOT NULL DEFAULT 0 COMMENT '是否已读：0 未读 / 1 已读',
  `created_at` datetime NULL DEFAULT NULL COMMENT '生成时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_user_read`(`user_id` ASC, `is_read` ASC) USING BTREE,
  INDEX `idx_created`(`created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 297 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '站内消息表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_school
-- ----------------------------
DROP TABLE IF EXISTS `edu_school`;
CREATE TABLE `edu_school`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `school_name` varchar(150) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '学校名称',
  `school_code` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '学校标识',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_edu_school_code`(`school_code` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 111 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '学校表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_school_verify_request
-- ----------------------------
DROP TABLE IF EXISTS `edu_school_verify_request`;
CREATE TABLE `edu_school_verify_request`  (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `school_name` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '待核验学校名称',
  `school_name_raw` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '识别出的学校名称原文',
  `user_id` bigint NULL DEFAULT NULL COMMENT '发起用户',
  `real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '申请人真实姓名',
  `report_image_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '学信网截图URL',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED',
  `reason` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '驳回原因',
  `school_id` bigint NULL DEFAULT NULL COMMENT '审核通过后创建的学校ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '申请时间',
  `audited_at` datetime NULL DEFAULT NULL COMMENT '审核时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_status`(`status` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '新学校核验申请' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_user_behavior
-- ----------------------------
DROP TABLE IF EXISTS `edu_user_behavior`;
CREATE TABLE `edu_user_behavior`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `behavior_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '行为：VIEW 浏览 / COLLECT 收藏 / MASTERY 掌握标记 / AI_ANALYZE AI分析',
  `target_type` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对象类型：NOTE/KNOWLEDGE/COURSE',
  `target_id` bigint NOT NULL COMMENT '对象 ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '行为时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_behavior_user`(`user_id` ASC, `behavior_type` ASC, `created_at` ASC) USING BTREE,
  INDEX `idx_behavior_target`(`target_type` ASC, `target_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 177 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户学习行为记录' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for edu_user_follow
-- ----------------------------
DROP TABLE IF EXISTS `edu_user_follow`;
CREATE TABLE `edu_user_follow`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '关注发起者用户ID',
  `target_user_id` bigint NOT NULL COMMENT '被关注用户ID',
  `created_at` datetime NULL DEFAULT NULL COMMENT '关注时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_user_target`(`user_id` ASC, `target_user_id` ASC) USING BTREE,
  INDEX `idx_target`(`target_user_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 6 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户关注关系表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for storage_object
-- ----------------------------
DROP TABLE IF EXISTS `storage_object`;
CREATE TABLE `storage_object`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `uploader_id` bigint NOT NULL COMMENT '上传者用户 ID',
  `object_key` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '对象 key（后端生成，防路径穿越）',
  `original_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '原始文件名',
  `content_type` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'MIME 类型',
  `file_size` bigint NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
  `sha256` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'SHA256 摘要',
  `backend` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'local' COMMENT '存储后端：local / cos',
  `biz_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'other' COMMENT '业务场景：avatar/course_intro/note_file/other',
  `public_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '公开访问 URL（COS 私有读时为空，用签名 URL）',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 1 是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_storage_uploader`(`uploader_id` ASC, `deleted` ASC) USING BTREE,
  INDEX `idx_storage_key`(`object_key` ASC) USING BTREE,
  INDEX `idx_storage_biz`(`biz_type` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 25 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '通用对象存储记录表（本地/COS，链接入库）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_advertisement
-- ----------------------------
DROP TABLE IF EXISTS `sys_advertisement`;
CREATE TABLE `sys_advertisement`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '广告ID',
  `title` varchar(200) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '瀑布流卡片标题',
  `cover_url` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '瀑布流卡片封面URL',
  `merchant_name` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '商家名称（展示为用户昵称）',
  `merchant_avatar_url` varchar(1024) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '商家头像URL（展示为用户头像）',
  `display_text` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '广告页中间显示的文本',
  `target_url` varchar(2048) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '广告页加载的广告链接',
  `slot` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'RECOMMEND' COMMENT '投放位置：RECOMMEND 推荐 / CAMPUS 校园圈',
  `frequency` int NOT NULL DEFAULT 20 COMMENT '每 N 条普通内容出现一次，范围 1-1000',
  `enabled` tinyint NOT NULL DEFAULT 0 COMMENT '是否启用：1启用 0停用',
  `sort_order` int NOT NULL DEFAULT 0 COMMENT '同位置多条启用广告的排序',
  `created_by` bigint NULL DEFAULT NULL COMMENT '创建管理员ID',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  `scope` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'BOTH' COMMENT '显示范围：BOTH 两种模式 / SCHOOL 仅本校 / ALL 仅全校园',
  `school_frequency` int NULL DEFAULT NULL COMMENT '本校模式出现频率（留空沿用 frequency）',
  `all_frequency` int NULL DEFAULT NULL COMMENT '全校园模式出现频率（留空沿用 frequency）',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_slot_enabled`(`slot` ASC, `enabled` ASC, `sort_order` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 3 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '广告投放配置表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_audit_record
-- ----------------------------
DROP TABLE IF EXISTS `sys_audit_record`;
CREATE TABLE `sys_audit_record`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `biz_type` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '业务类型：NOTE_SHARE / KNOWLEDGE_IN / REMOVAL 等',
  `biz_id` bigint NULL DEFAULT NULL COMMENT '业务 ID',
  `operator_id` bigint NULL DEFAULT NULL COMMENT '操作人（内部能力）',
  `source` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'SYSTEM' COMMENT '审核来源：MANUAL 人工 / SYSTEM 系统 / AI 智能',
  `action` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '动作',
  `detail` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '详情',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_audit_biz`(`biz_type` ASC, `biz_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 4 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '合规审计记录表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_file
-- ----------------------------
DROP TABLE IF EXISTS `sys_file`;
CREATE TABLE `sys_file`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `uploader_id` bigint NOT NULL COMMENT '上传者',
  `original_name` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '原始文件名',
  `storage_key` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '存储路径（服务端生成，防路径穿越）',
  `content_type` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'MIME 类型',
  `file_size` bigint NOT NULL DEFAULT 0 COMMENT '文件大小（字节）',
  `sha256` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '文件摘要（完整性校验）',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_file_uploader`(`uploader_id` ASC) USING BTREE,
  INDEX `idx_file_sha256`(`sha256` ASC) USING BTREE
) ENGINE = InnoDB CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '文件记录表（大文件不入库）' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_operation_log
-- ----------------------------
DROP TABLE IF EXISTS `sys_operation_log`;
CREATE TABLE `sys_operation_log`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NULL DEFAULT NULL COMMENT '用户 ID',
  `username` varchar(64) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作者账号',
  `module` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '模块',
  `operation` varchar(100) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '操作',
  `success` tinyint NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
  `ip` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT 'IP',
  `detail` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '补充说明',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_log_user`(`user_id` ASC, `created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 155 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '操作日志表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_sync_task
-- ----------------------------
DROP TABLE IF EXISTS `sys_sync_task`;
CREATE TABLE `sys_sync_task`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `user_id` bigint NOT NULL COMMENT '用户 ID',
  `source` varchar(30) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '数据来源：LEARNING_PASS',
  `status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'PROCESSING' COMMENT '状态',
  `total_count` int NOT NULL DEFAULT 0 COMMENT '总数量',
  `success_count` int NOT NULL DEFAULT 0 COMMENT '成功数量',
  `fail_count` int NOT NULL DEFAULT 0 COMMENT '失败数量',
  `result_json` json NULL COMMENT '同步结果（新增/已有/更新/无法匹配/已归档）',
  `error_msg` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '错误信息',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  PRIMARY KEY (`id`) USING BTREE,
  INDEX `idx_sync_user`(`user_id` ASC, `created_at` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 2 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '课程同步任务表' ROW_FORMAT = Dynamic;

-- ----------------------------
-- Table structure for sys_user
-- ----------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user`  (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '用户名',
  `password` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL COMMENT '密码哈希（BCrypt）',
  `nickname` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '昵称',
  `avatar` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '头像地址',
  `school_id` bigint NULL DEFAULT NULL COMMENT '学校 ID',
  `bio` varchar(500) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '个人简介',
  `role` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'STUDENT' COMMENT '角色：STUDENT 学生 / ADMIN 管理员',
  `cert_status` varchar(20) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NOT NULL DEFAULT 'UNVERIFIED' COMMENT '学校认证：UNVERIFIED 未认证 / PENDING 待审核 / CERTIFIED 已认证 / REJECTED 已驳回',
  `cert_real_name` varchar(50) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '学籍报告识别的真实姓名',
  `cert_school_id` bigint NULL DEFAULT NULL COMMENT '学籍报告识别并确认的学校 ID',
  `cert_audited_by` bigint NULL DEFAULT NULL COMMENT '认证审核管理员 ID',
  `cert_audited_at` datetime NULL DEFAULT NULL COMMENT '认证审核时间',
  `cert_reason` varchar(255) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '认证驳回原因',
  `cert_report_image_url` varchar(1000) CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci NULL DEFAULT NULL COMMENT '学信网学籍在线验证报告截图URL',
  `status` tinyint NOT NULL DEFAULT 1 COMMENT '状态：1 正常 0 禁用',
  `deleted` tinyint NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否 1 是',
  `created_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `updated_at` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`) USING BTREE,
  UNIQUE INDEX `uk_sys_user_username`(`username` ASC) USING BTREE,
  INDEX `idx_sys_user_school`(`school_id` ASC) USING BTREE
) ENGINE = InnoDB AUTO_INCREMENT = 116 CHARACTER SET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci COMMENT = '用户表' ROW_FORMAT = Dynamic;

SET FOREIGN_KEY_CHECKS = 1;
