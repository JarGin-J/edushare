package com.edushare.note.service;

import com.edushare.note.dto.ContentReviewItem;

import java.util.List;

/**
 * 内容审核队列（Redis ZSet，score=提交时间戳）。
 * 新发笔记分享 / 校园帖先入队，B 端审核工作台从此读取；过审后由 B 端固化 SQL 状态并出队。
 */
public interface ContentReviewQueueService {

    /** 入队一条待审内容 */
    void enqueue(ContentReviewItem item);

    /** 分页读取待审队列（按提交时间倒序） */
    List<ContentReviewItem> list(int page, int size);

    /** 待审总数 */
    long size();

    /** 出队（审核完成后移除） */
    void remove(String type, Long bizId);

    /** 队列是否启用 */
    boolean enabled();
}
