package com.edushare.knowledge.service;

import com.edushare.knowledge.dto.FavoriteItemRequest;
import com.edushare.knowledge.dto.FavoriteRequest;
import com.edushare.knowledge.dto.FavoriteShareRequest;
import com.edushare.knowledge.entity.EduFavoriteGrant;
import com.edushare.knowledge.entity.EduFavoriteItem;
import com.edushare.knowledge.entity.EduKnowledgeFavorite;
import com.edushare.system.entity.SysUser;

import java.util.List;

/** 收藏夹与置顶业务契约（私有 / 公共共享 / 指定用户共享 + 三位置置顶） */
public interface KnowledgeFavoriteService {
    // ---- 收藏夹（合集）----
    /** 收藏夹首页：我创建的 + 别人共享给我的，可按可见性筛选 */
    List<EduKnowledgeFavorite> listFavorites(Long userId, String visibilityFilter);
    /** 按用户查其公开（PUBLIC）合集，无需登录；返回实体 List */
    List<EduKnowledgeFavorite> publicFavoritesByUser(Long userId);
    EduKnowledgeFavorite createFavorite(Long userId, FavoriteRequest request);
    EduKnowledgeFavorite updateFavorite(Long userId, Long favoriteId, FavoriteRequest request);
    void deleteFavorite(Long userId, Long favoriteId);
    /** 设置可见性/共享权限（仅创建者可操作） */
    EduKnowledgeFavorite shareFavorite(Long userId, Long favoriteId, FavoriteShareRequest request);
    /** 共享用户列表（仅创建者可查看） */
    List<EduFavoriteGrant> listGrants(Long userId, Long favoriteId);
    /** 候选用户列表（用于指定用户共享，排除自己和已授权） */
    List<SysUser> candidateUsers(Long userId, Long favoriteId);

    // ---- 收藏夹条目 ----
    List<EduFavoriteItem> listItems(Long userId, Long favoriteId);
    EduFavoriteItem addItem(Long userId, Long favoriteId, FavoriteItemRequest request);
    void removeItem(Long userId, Long favoriteId, String itemType, Long itemId);
    /** 收藏夹内置顶开关 */
    EduFavoriteItem toggleItemPin(Long userId, Long favoriteId, Long itemId, boolean pinned);

    // ---- 知识内容置顶（GLOBAL 知识库 / COURSE 课程内）----
    /** scope: GLOBAL / COURSE；pinned: true 置顶 / false 取消 */
    void setKnowledgePin(Long userId, Long contentId, String scope, boolean pinned);
}
