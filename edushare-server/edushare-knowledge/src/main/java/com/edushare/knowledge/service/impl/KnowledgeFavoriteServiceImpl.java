package com.edushare.knowledge.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.knowledge.dto.FavoriteItemRequest;
import com.edushare.knowledge.dto.FavoriteRequest;
import com.edushare.knowledge.dto.FavoriteShareRequest;
import com.edushare.knowledge.entity.*;
import com.edushare.knowledge.mapper.*;
import com.edushare.knowledge.service.KnowledgeFavoriteService;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/** 收藏夹与置顶业务实现（私有 / 公共共享 / 指定用户共享 + 三位置置顶） */
@Service
public class KnowledgeFavoriteServiceImpl implements KnowledgeFavoriteService {

    private static final String VIS_PRIVATE = "PRIVATE";
    private static final String VIS_PUBLIC = "PUBLIC";
    private static final String VIS_SHARED = "SHARED";
    private static final String PERM_OWNER = "OWNER";
    private static final String PERM_VIEW = "VIEW";
    private static final String PERM_EDIT = "EDIT";
    private static final String DEFAULT_FAVORITE_NAME = "默认收藏夹";

    private final EduKnowledgeFavoriteMapper favoriteMapper;
    private final EduFavoriteItemMapper itemMapper;
    private final EduKnowledgeContentMapper contentMapper;
    private final EduFavoriteGrantMapper grantMapper;
    private final SysUserMapper userMapper;

    public KnowledgeFavoriteServiceImpl(EduKnowledgeFavoriteMapper favoriteMapper,
                                         EduFavoriteItemMapper itemMapper,
                                         EduKnowledgeContentMapper contentMapper,
                                         EduFavoriteGrantMapper grantMapper,
                                         SysUserMapper userMapper) {
        this.favoriteMapper = favoriteMapper;
        this.itemMapper = itemMapper;
        this.contentMapper = contentMapper;
        this.grantMapper = grantMapper;
        this.userMapper = userMapper;
    }

    // ---------------- 收藏夹 ----------------
    @Override
    public List<EduKnowledgeFavorite> listFavorites(Long userId, String visibilityFilter) {
        // 1) 我创建的
        List<EduKnowledgeFavorite> all = new ArrayList<>(favoriteMapper.selectList(
                new LambdaQueryWrapper<EduKnowledgeFavorite>()
                        .eq(EduKnowledgeFavorite::getUserId, userId)));
        ensureDefaultFavorite(userId, all);
        // 2) 公共共享（非我的）
        all.addAll(favoriteMapper.selectList(new LambdaQueryWrapper<EduKnowledgeFavorite>()
                .eq(EduKnowledgeFavorite::getVisibility, VIS_PUBLIC)
                .ne(EduKnowledgeFavorite::getUserId, userId)));
        // 3) 指定用户共享给我的（非我的）
        List<EduFavoriteGrant> grants = grantMapper.selectList(
                new LambdaQueryWrapper<EduFavoriteGrant>().eq(EduFavoriteGrant::getUserId, userId));
        Set<Long> grantedIds = grants.stream().map(EduFavoriteGrant::getFavoriteId).collect(Collectors.toSet());
        if (!grantedIds.isEmpty()) {
            all.addAll(favoriteMapper.selectList(new LambdaQueryWrapper<EduKnowledgeFavorite>()
                    .in(EduKnowledgeFavorite::getId, grantedIds)
                    .ne(EduKnowledgeFavorite::getUserId, userId)));
        }
        // 去重（同一收藏夹可能同时命中多条）
        Map<Long, EduKnowledgeFavorite> unique = new LinkedHashMap<>();
        for (EduKnowledgeFavorite f : all) unique.putIfAbsent(f.getId(), f);
        // 标记当前用户权限 + 按可见性筛选
        List<EduKnowledgeFavorite> result = new ArrayList<>();
        for (EduKnowledgeFavorite f : unique.values()) {
            String perm = permissionOf(userId, f, grants);
            f.setMyPermission(perm);
            if (visibilityFilter != null && !visibilityFilter.isBlank()
                    && !normalizeVisibility(visibilityFilter).equals(f.getVisibility())) {
                continue;
            }
            result.add(f);
        }
        result.sort(Comparator.comparingInt((EduKnowledgeFavorite f) -> f.getSortOrder() == null ? 0 : f.getSortOrder())
                .thenComparing(EduKnowledgeFavorite::getId, Comparator.reverseOrder()));
        return result;
    }

    @Override
    public List<EduKnowledgeFavorite> publicFavoritesByUser(Long userId) {
        return favoriteMapper.selectList(new LambdaQueryWrapper<EduKnowledgeFavorite>()
                .eq(EduKnowledgeFavorite::getUserId, userId)
                .eq(EduKnowledgeFavorite::getVisibility, VIS_PUBLIC)
                .orderByAsc(EduKnowledgeFavorite::getSortOrder)
                .orderByDesc(EduKnowledgeFavorite::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EduKnowledgeFavorite createFavorite(Long userId, FavoriteRequest request) {
        String vis = normalizeVisibility(request.getVisibility());
        // 未通过学校认证的用户不能创建 PUBLIC 公开收藏夹
        if (VIS_PUBLIC.equals(vis)) {
            requireCertified(userId);
        }
        EduKnowledgeFavorite f = new EduKnowledgeFavorite();
        f.setUserId(userId);
        f.setName(request.getName());
        f.setDescription(request.getDescription());
        f.setVisibility(vis);
        // 默认收藏夹只能由后端自动创建，禁止客户端伪造
        f.setIsDefault(0);
        f.setSortOrder(request.getSortOrder() == null ? 0 : request.getSortOrder());
        f.setCreatedAt(LocalDateTime.now());
        favoriteMapper.insert(f);
        f.setMyPermission(PERM_OWNER);
        return f;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EduKnowledgeFavorite updateFavorite(Long userId, Long favoriteId, FavoriteRequest request) {
        EduKnowledgeFavorite f = requireEditable(userId, favoriteId);
        if (isDefault(f)) throw new BizException(ErrorCode.CONFLICT, "默认收藏夹不能修改");
        if (request.getName() != null && !request.getName().isBlank()) f.setName(request.getName());
        f.setDescription(request.getDescription());
        if (request.getSortOrder() != null) f.setSortOrder(request.getSortOrder());
        if (request.getVisibility() != null && !request.getVisibility().isBlank()) {
            String newVis = normalizeVisibility(request.getVisibility());
            // 未通过学校认证的用户不能把收藏夹改为 PUBLIC
            if (VIS_PUBLIC.equals(newVis) && !VIS_PUBLIC.equals(f.getVisibility())) {
                requireCertified(userId);
            }
            f.setVisibility(newVis);
        }
        f.setUpdatedAt(LocalDateTime.now());
        favoriteMapper.updateById(f);
        return f;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteFavorite(Long userId, Long favoriteId) {
        EduKnowledgeFavorite f = requireOwner(userId, favoriteId);
        if (isDefault(f)) throw new BizException(ErrorCode.CONFLICT, "默认收藏夹不能删除");
        favoriteMapper.deleteById(favoriteId);
        itemMapper.delete(new LambdaQueryWrapper<EduFavoriteItem>()
                .eq(EduFavoriteItem::getFavoriteId, favoriteId));
        grantMapper.delete(new LambdaQueryWrapper<EduFavoriteGrant>()
                .eq(EduFavoriteGrant::getFavoriteId, favoriteId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EduKnowledgeFavorite shareFavorite(Long userId, Long favoriteId, FavoriteShareRequest request) {
        EduKnowledgeFavorite f = requireOwner(userId, favoriteId);
        String vis = normalizeVisibility(request.getVisibility());
        // 未通过学校认证的用户不能把收藏夹共享为 PUBLIC
        if (VIS_PUBLIC.equals(vis)) {
            requireCertified(userId);
        }
        f.setVisibility(vis);
        f.setUpdatedAt(LocalDateTime.now());
        favoriteMapper.updateById(f);

        // 重建授权：仅 SHARED 时写入指定用户
        grantMapper.delete(new LambdaQueryWrapper<EduFavoriteGrant>()
                .eq(EduFavoriteGrant::getFavoriteId, favoriteId));
        if (VIS_SHARED.equals(vis) && request.getUserIds() != null) {
            String perm = normalizePermission(request.getPermission());
            for (Long uid : request.getUserIds()) {
                if (uid == null || uid.equals(userId)) continue;
                EduFavoriteGrant g = new EduFavoriteGrant();
                g.setFavoriteId(favoriteId);
                g.setUserId(uid);
                g.setPermission(perm);
                g.setCreatedAt(LocalDateTime.now());
                grantMapper.insert(g);
            }
        }
        f.setMyPermission(PERM_OWNER);
        return f;
    }

    @Override
    public List<EduFavoriteGrant> listGrants(Long userId, Long favoriteId) {
        requireOwner(userId, favoriteId);
        return grantMapper.selectList(new LambdaQueryWrapper<EduFavoriteGrant>()
                .eq(EduFavoriteGrant::getFavoriteId, favoriteId)
                .orderByAsc(EduFavoriteGrant::getUserId));
    }

    @Override
    public List<SysUser> candidateUsers(Long userId, Long favoriteId) {
        requireOwner(userId, favoriteId);
        List<SysUser> users = userMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getDeleted, 0)
                .ne(SysUser::getId, userId)
                .orderByAsc(SysUser::getId));
        Set<Long> granted = grantMapper.selectList(new LambdaQueryWrapper<EduFavoriteGrant>()
                        .eq(EduFavoriteGrant::getFavoriteId, favoriteId)).stream()
                .map(EduFavoriteGrant::getUserId).collect(Collectors.toSet());
        List<SysUser> result = new ArrayList<>();
        for (SysUser u : users) {
            if (granted.contains(u.getId())) continue;
            u.setPassword(null); // 绝不外传密码
            result.add(u);
        }
        return result;
    }

    // ---------------- 收藏夹条目 ----------------
    @Override
    public List<EduFavoriteItem> listItems(Long userId, Long favoriteId) {
        requireFavorite(userId, favoriteId); // VIEW 也可查看
        return itemMapper.selectList(new LambdaQueryWrapper<EduFavoriteItem>()
                .eq(EduFavoriteItem::getFavoriteId, favoriteId)
                .orderByDesc(EduFavoriteItem::getPinned)
                .orderByAsc(EduFavoriteItem::getSortOrder)
                .orderByDesc(EduFavoriteItem::getId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EduFavoriteItem addItem(Long userId, Long favoriteId, FavoriteItemRequest request) {
        requireEditable(userId, favoriteId);
        String type = normalizeType(request.getItemType());
        if (request.getItemId() == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "条目 ID 不能为空");
        }
        EduFavoriteItem exists = itemMapper.selectOne(new LambdaQueryWrapper<EduFavoriteItem>()
                .eq(EduFavoriteItem::getFavoriteId, favoriteId)
                .eq(EduFavoriteItem::getItemType, type)
                .eq(EduFavoriteItem::getItemId, request.getItemId())
                .last("LIMIT 1"));
        if (exists != null) return exists;
        EduFavoriteItem item = new EduFavoriteItem();
        item.setFavoriteId(favoriteId);
        item.setItemType(type);
        item.setItemId(request.getItemId());
        item.setTitle(request.getTitle());
        item.setPinned(0);
        item.setSortOrder(0);
        item.setCreatedAt(LocalDateTime.now());
        itemMapper.insert(item);
        return item;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void removeItem(Long userId, Long favoriteId, String itemType, Long itemId) {
        requireEditable(userId, favoriteId);
        String type = normalizeType(itemType);
        itemMapper.delete(new LambdaQueryWrapper<EduFavoriteItem>()
                .eq(EduFavoriteItem::getFavoriteId, favoriteId)
                .eq(EduFavoriteItem::getItemType, type)
                .eq(EduFavoriteItem::getItemId, itemId));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public EduFavoriteItem toggleItemPin(Long userId, Long favoriteId, Long itemId, boolean pinned) {
        requireEditable(userId, favoriteId);
        EduFavoriteItem item = itemMapper.selectOne(new LambdaQueryWrapper<EduFavoriteItem>()
                .eq(EduFavoriteItem::getFavoriteId, favoriteId)
                .eq(EduFavoriteItem::getItemId, itemId)
                .last("LIMIT 1"));
        if (item == null) throw new BizException(ErrorCode.NOT_FOUND, "收藏条目不存在");
        item.setPinned(pinned ? 1 : 0);
        itemMapper.updateById(item);
        return item;
    }

    // ---------------- 知识内容置顶 ----------------
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setKnowledgePin(Long userId, Long contentId, String scope, boolean pinned) {
        // 安全修复：置顶（全局/课程）仅管理员可操作，防止任意登录用户越权置顶
        requireAdmin(userId);
        EduKnowledgeContent content = contentMapper.selectById(contentId);
        if (content == null) throw new BizException(ErrorCode.NOT_FOUND, "知识内容不存在");
        String s = scope == null ? "" : scope.trim().toUpperCase();
        if ("GLOBAL".equals(s)) {
            content.setPinGlobal(pinned ? 1 : 0);
        } else if ("COURSE".equals(s)) {
            content.setPinCourse(pinned ? 1 : 0);
        } else {
            throw new BizException(ErrorCode.BAD_REQUEST, "置顶范围必须为 GLOBAL / COURSE");
        }
        contentMapper.updateById(content);
    }

    // ---------------- 内部方法 ----------------
    /** 当前用户对收藏夹的权限：OWNER / EDIT / VIEW；不可访问则抛 FORBIDDEN */
    private String permissionOf(Long userId, EduKnowledgeFavorite f, List<EduFavoriteGrant> grants) {
        if (f.getUserId().equals(userId)) return PERM_OWNER;
        String vis = f.getVisibility() == null ? VIS_PRIVATE : f.getVisibility();
        if (VIS_PUBLIC.equals(vis)) {
            // 公共共享：默认仅查看（若单独授权过则为 EDIT）
            return resolveGrantPermission(userId, f.getId(), grants, PERM_VIEW);
        }
        if (VIS_SHARED.equals(vis)) {
            return resolveGrantPermission(userId, f.getId(), grants, null);
        }
        throw new BizException(ErrorCode.FORBIDDEN, "无权访问该收藏夹");
    }

    private String resolveGrantPermission(Long userId, Long favoriteId, List<EduFavoriteGrant> grants, String fallback) {
        if (grants != null) {
            for (EduFavoriteGrant g : grants) {
                if (g.getFavoriteId().equals(favoriteId) && g.getUserId().equals(userId)) {
                    return normalizePermission(g.getPermission());
                }
            }
        }
        EduFavoriteGrant g = grantMapper.selectOne(new LambdaQueryWrapper<EduFavoriteGrant>()
                .eq(EduFavoriteGrant::getFavoriteId, favoriteId)
                .eq(EduFavoriteGrant::getUserId, userId).last("LIMIT 1"));
        if (g != null) return normalizePermission(g.getPermission());
        if (fallback == null) throw new BizException(ErrorCode.FORBIDDEN, "无权访问该收藏夹");
        return fallback;
    }

    /** 可访问（OWNER/EDIT/VIEW） */
    private EduKnowledgeFavorite requireFavorite(Long userId, Long favoriteId) {
        EduKnowledgeFavorite f = favoriteMapper.selectById(favoriteId);
        if (f == null) throw new BizException(ErrorCode.NOT_FOUND, "收藏夹不存在");
        permissionOf(userId, f, null);
        return f;
    }

    /** 可编辑（OWNER/EDIT） */
    private EduKnowledgeFavorite requireEditable(Long userId, Long favoriteId) {
        EduKnowledgeFavorite f = favoriteMapper.selectById(favoriteId);
        if (f == null) throw new BizException(ErrorCode.NOT_FOUND, "收藏夹不存在");
        String perm = permissionOf(userId, f, null);
        if (!PERM_OWNER.equals(perm) && !PERM_EDIT.equals(perm)) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅查看权限，不能修改此收藏夹");
        }
        return f;
    }

    /** 仅创建者 */
    private EduKnowledgeFavorite requireOwner(Long userId, Long favoriteId) {
        EduKnowledgeFavorite f = favoriteMapper.selectById(favoriteId);
        if (f == null || !f.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "收藏夹不存在或无操作权限");
        }
        return f;
    }

    /** 首次读取收藏夹列表时幂等补齐默认收藏夹，避免老用户/删库后缺失。 */
    private void ensureDefaultFavorite(Long userId, List<EduKnowledgeFavorite> mine) {
        for (EduKnowledgeFavorite f : mine) {
            if (isDefault(f) || DEFAULT_FAVORITE_NAME.equals(f.getName())) {
                if (!isDefault(f)) {
                    f.setIsDefault(1);
                    favoriteMapper.updateById(f);
                }
                return;
            }
        }
        EduKnowledgeFavorite f = new EduKnowledgeFavorite();
        f.setUserId(userId);
        f.setName(DEFAULT_FAVORITE_NAME);
        f.setVisibility(VIS_PRIVATE);
        f.setIsDefault(1);
        f.setSortOrder(0);
        f.setCreatedAt(LocalDateTime.now());
        favoriteMapper.insert(f);
        mine.add(f);
    }

    private boolean isDefault(EduKnowledgeFavorite f) {
        return f != null && f.getIsDefault() != null && f.getIsDefault() == 1;
    }

    /** 管理员校验：置顶等敏感操作仅 ADMIN 可执行 */
    private void requireAdmin(Long userId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可操作知识置顶");
        }
    }

    /** 学校认证校验：仅 CERTIFIED 用户可创建/改为 PUBLIC 公开收藏夹 */
    private void requireCertified(Long userId) {
        if (userId == null) throw new BizException(ErrorCode.UNAUTHORIZED);
        SysUser user = userMapper.selectById(userId);
        if (user == null || !"CERTIFIED".equals(user.getCertStatus())) {
            throw new BizException(ErrorCode.CERT_NOT_CERTIFIED,
                    "请先通过学校认证，再创建公开知识库");
        }
    }

    private String normalizeVisibility(String v) {
        String s = v == null ? "" : v.trim().toUpperCase();
        if (VIS_PRIVATE.equals(s) || VIS_PUBLIC.equals(s) || VIS_SHARED.equals(s)) return s;
        return VIS_PRIVATE;
    }

    private String normalizePermission(String p) {
        String s = p == null ? "" : p.trim().toUpperCase();
        return PERM_EDIT.equals(s) ? PERM_EDIT : PERM_VIEW;
    }

    private String normalizeType(String itemType) {
        String t = itemType == null ? "" : itemType.trim().toUpperCase();
        if (!"KNOWLEDGE".equals(t) && !"FILE".equals(t) && !"NOTE".equals(t)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "条目类型必须为 KNOWLEDGE / FILE / NOTE");
        }
        return t;
    }
}
