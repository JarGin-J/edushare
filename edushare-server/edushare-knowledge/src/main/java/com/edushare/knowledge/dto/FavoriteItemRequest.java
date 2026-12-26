package com.edushare.knowledge.dto;

import lombok.Data;

/** 收藏夹条目请求：itemType=KNOWLEDGE/FILE，itemId 为知识内容或文件 ID */
@Data
public class FavoriteItemRequest {
    /** KNOWLEDGE / FILE */
    private String itemType;
    private Long itemId;
    private String title;
}
