package com.edushare.knowledge.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/** 新建/编辑收藏夹请求 */
@Data
public class FavoriteRequest {
    @NotBlank(message = "收藏夹名称不能为空")
    private String name;
    private String description;
    /** 可见性：PRIVATE / PUBLIC / SHARED，空默认 PRIVATE */
    private String visibility;
    private Integer sortOrder;
    /** 是否默认收藏夹：仅后端自动创建时置 1，客户端不可指定 */
    private Boolean isDefault;
}
