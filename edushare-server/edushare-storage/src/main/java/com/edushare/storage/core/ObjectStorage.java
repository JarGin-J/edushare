package com.edushare.storage.core;

import java.io.InputStream;

/**
 * 统一对象存储抽象：屏蔽本地文件系统与腾讯云 COS 的差异。
 * 所有对象以 key 唯一标识（形如 users/2026/08/uuid.jpg），业务只依赖此接口。
 */
public interface ObjectStorage {

    /** 存储后端标识：local / cos */
    String backend();

    /** 上传字节流，返回对象访问 URL（本地=可访问路径，COS=签名或公网 URL） */
    String put(String key, InputStream data, long contentLength, String contentType) throws Exception;

    /** 读取对象字节（用于后端内联预览/AI 识别等） */
    byte[] get(String key) throws Exception;

    /** 删除对象 */
    void delete(String key) throws Exception;

    /** 生成带有效期的访问 URL（签名 URL）；本地实现返回可访问路径 */
    String signedUrl(String key, long expireSeconds) throws Exception;

    /** 该 key 是否存在 */
    boolean exists(String key) throws Exception;
}
