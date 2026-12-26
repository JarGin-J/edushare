package com.edushare.knowledge.dto;

import lombok.Data;

import java.util.List;

/** 收藏夹可见性/权限设置请求 */
@Data
public class FavoriteShareRequest {
    /** 可见性：PRIVATE 私有 / PUBLIC 公共共享 / SHARED 指定用户共享 */
    private String visibility;
    /** 指定用户共享时的被授权用户 ID 列表 */
    private List<Long> userIds;
    /** 授予权限：VIEW 仅查看 / EDIT 可编辑（对 userIds 全体生效） */
    private String permission;
}
