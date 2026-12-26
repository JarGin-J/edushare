package com.edushare.note.dto;

import lombok.Data;

/** 当前用户对某笔记的收藏与掌握状态 */
@Data
public class FavoriteStatusResponse {
    /** 是否已收藏 */
    private boolean favorite;
    /** 掌握状态：NONE / MASTERED / UNMASTERED */
    private String masteredStatus;
}
