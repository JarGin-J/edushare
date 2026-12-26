package com.edushare.knowledge.controller;

import com.edushare.common.response.Result;
import com.edushare.knowledge.dto.FavoriteItemRequest;
import com.edushare.knowledge.dto.FavoriteRequest;
import com.edushare.knowledge.dto.FavoriteShareRequest;
import com.edushare.knowledge.entity.EduFavoriteGrant;
import com.edushare.knowledge.entity.EduFavoriteItem;
import com.edushare.knowledge.entity.EduKnowledgeFavorite;
import com.edushare.knowledge.service.KnowledgeFavoriteService;
import com.edushare.system.entity.SysUser;
import com.edushare.security.context.LoginUserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 收藏夹（合集）与置顶接口：个人私有收藏夹 + 三位置置顶 */
@Tag(name = "收藏夹与置顶", description = "个人私有收藏夹 / 知识库置顶 / 课程内置顶 / 收藏夹内置顶")
@RestController
@RequestMapping("/api/v1/favorites")
public class KnowledgeFavoriteController {

    private final KnowledgeFavoriteService service;

    public KnowledgeFavoriteController(KnowledgeFavoriteService service) {
        this.service = service;
    }

    @Operation(summary = "按用户查其公开（PUBLIC）合集，无需登录")
    @GetMapping("/user/{userId}")
    public Result<List<EduKnowledgeFavorite>> publicFavorites(@PathVariable Long userId) {
        return Result.ok(service.publicFavoritesByUser(userId));
    }

    @Operation(summary = "收藏夹首页：我创建的 + 别人共享的，可按 visibility 筛选")
    @GetMapping
    public Result<List<EduKnowledgeFavorite>> list(
            @RequestParam(required = false) String visibility) {
        return Result.ok(service.listFavorites(LoginUserContext.getUserId(), visibility));
    }

    @Operation(summary = "新建收藏夹")
    @PostMapping
    public Result<EduKnowledgeFavorite> create(@Valid @RequestBody FavoriteRequest request) {
        return Result.ok(service.createFavorite(LoginUserContext.getUserId(), request));
    }

    @Operation(summary = "编辑收藏夹")
    @PutMapping("/{id}")
    public Result<EduKnowledgeFavorite> update(@PathVariable Long id, @RequestBody FavoriteRequest request) {
        return Result.ok(service.updateFavorite(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "删除收藏夹")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        service.deleteFavorite(LoginUserContext.getUserId(), id);
        return Result.ok();
    }

    @Operation(summary = "设置收藏夹可见性/共享权限（仅创建者）")
    @PutMapping("/{id}/share")
    public Result<EduKnowledgeFavorite> share(@PathVariable Long id,
                                              @RequestBody FavoriteShareRequest request) {
        return Result.ok(service.shareFavorite(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "共享用户列表（仅创建者）")
    @GetMapping("/{id}/grants")
    public Result<List<EduFavoriteGrant>> grants(@PathVariable Long id) {
        return Result.ok(service.listGrants(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "可授权用户候选列表（排除自己和已授权）")
    @GetMapping("/{id}/candidates")
    public Result<List<SysUser>> candidates(@PathVariable Long id) {
        return Result.ok(service.candidateUsers(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "收藏夹内条目列表（置顶优先）")
    @GetMapping("/{id}/items")
    public Result<List<EduFavoriteItem>> items(@PathVariable Long id) {
        return Result.ok(service.listItems(LoginUserContext.getUserId(), id));
    }

    @Operation(summary = "添加收藏条目（知识内容/外部文件）")
    @PostMapping("/{id}/items")
    public Result<EduFavoriteItem> addItem(@PathVariable Long id, @Valid @RequestBody FavoriteItemRequest request) {
        return Result.ok(service.addItem(LoginUserContext.getUserId(), id, request));
    }

    @Operation(summary = "移除收藏条目")
    @DeleteMapping("/{id}/items")
    public Result<Void> removeItem(@PathVariable Long id,
                                   @RequestParam String itemType,
                                   @RequestParam Long itemId) {
        service.removeItem(LoginUserContext.getUserId(), id, itemType, itemId);
        return Result.ok();
    }

    @Operation(summary = "收藏夹内置顶开关")
    @PostMapping("/{id}/items/{itemId}/pin")
    public Result<EduFavoriteItem> pinItem(@PathVariable Long id,
                                           @PathVariable Long itemId,
                                           @RequestParam(defaultValue = "true") boolean pinned) {
        return Result.ok(service.toggleItemPin(LoginUserContext.getUserId(), id, itemId, pinned));
    }

    @Operation(summary = "知识置顶：scope=GLOBAL 知识库 / COURSE 课程内")
    @PostMapping("/knowledge/{contentId}/pin")
    public Result<Void> pinKnowledge(@PathVariable Long contentId,
                                     @RequestParam String scope,
                                     @RequestParam(defaultValue = "true") boolean pinned) {
        service.setKnowledgePin(LoginUserContext.getUserId(), contentId, scope, pinned);
        return Result.ok();
    }
}
