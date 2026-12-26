package com.edushare.common.exception;

import lombok.Getter;

/**
 * 业务异常枚举：集中定义错误码，避免各处散落魔法数字。
 * 4xx 段为客户端错误，5xx 段为服务端错误。
 */
@Getter
public enum ErrorCode {

    SUCCESS(200, "success"),
    BAD_REQUEST(400, "请求参数错误"),
    UNAUTHORIZED(401, "未登录或登录已失效"),
    FORBIDDEN(403, "无权限访问该资源"),
    NOT_FOUND(404, "资源不存在"),
    CONFLICT(409, "资源冲突"),
    INTERNAL_ERROR(500, "服务器内部错误"),

    // 认证相关
    USERNAME_EXISTS(1001, "用户名已存在"),
    LOGIN_FAILED(1002, "用户名或密码错误"),
    TOKEN_INVALID(1003, "Token 无效或已过期"),

    // 课程相关
    COURSE_AMBIGUOUS(2001, "课程存在多个匹配结果，需用户确认"),
    COURSE_NOT_MATCHED(2002, "未匹配到课程"),
    NOT_COURSE_MEMBER(2003, "当前用户不是该课程的成员"),

    // 笔记相关
    NOTE_NOT_FOUND(3001, "笔记不存在"),
    NOTE_NO_PERMISSION(3002, "无权访问或修改该笔记"),
    FILE_TYPE_NOT_ALLOWED(3003, "不支持的文件类型"),
    FILE_TOO_LARGE(3004, "文件大小超过限制"),

    // AI 相关
    AI_TASK_NOT_FOUND(4001, "分析任务不存在"),
    AI_ANALYSIS_FAILED(4002, "AI 分析失败"),
    INSUFFICIENT_SAMPLE(4003, "样本量不足，无法生成群体报告"),

    // 知识库相关
    KNOWLEDGE_REMOVED(5001, "知识内容已下架"),

    // 审核相关
    AUDIT_NOT_PENDING(6001, "该笔记不处于待审核状态"),
    AUDIT_SOURCE_INVALID(6002, "审核来源必须是 MANUAL / SYSTEM / AI 之一"),

    // OCR 相关
    OCR_ENGINE_UNAVAILABLE(7001, "OCR 引擎不可用（本地模型未就绪或训练数据缺失）"),
    OCR_RECOGNITION_FAILED(7002, "OCR 识别失败"),
    OCR_IMAGE_INVALID(7003, "图片为空或格式不支持"),
    OCR_API_NOT_CONFIGURED(7004, "大模型 OCR 未配置 API Key"),

    // 学校认证相关
    CERT_NOT_PENDING(8001, "当前账号不处于待审核状态"),
    CERT_SCHOOL_NOT_FOUND(8002, "未匹配到学校，请从候选列表选择"),
    CERT_NOT_CERTIFIED(8003, "学校认证未通过，无法创建公开知识库"),
    CERT_RECOGNIZE_FAILED(8004, "学籍报告识别失败，未能提取姓名或学校"),

    // 对象存储相关
    STORAGE_NOT_CONFIGURED(9001, "对象存储未配置（COS 密钥或桶信息缺失）"),
    STORAGE_OBJECT_NOT_FOUND(9002, "存储对象不存在"),
    STORAGE_UPLOAD_FAILED(9003, "文件上传失败"),
    STORAGE_TYPE_NOT_ALLOWED(9004, "不允许的存储文件类型");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }
}
