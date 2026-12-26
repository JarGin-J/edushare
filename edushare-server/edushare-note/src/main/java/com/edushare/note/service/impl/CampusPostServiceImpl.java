package com.edushare.note.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.page.PageResult;
import com.edushare.note.dto.ContentReviewItem;
import com.edushare.note.event.ContentReviewRequestedEvent;
import com.edushare.note.event.ContentReviewResultEvent;
import com.edushare.note.dto.CampusCommentDTO;
import com.edushare.note.dto.CampusCommentRequest;
import com.edushare.note.dto.CampusPostCreateRequest;
import com.edushare.note.dto.CampusPostDTO;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.CampusPostComment;
import com.edushare.note.entity.CampusPostLike;
import com.edushare.note.mapper.CampusPostCommentMapper;
import com.edushare.note.mapper.CampusPostLikeMapper;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.service.CampusPostService;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import com.edushare.system.service.OperationLogService;
import com.edushare.note.service.ContentReviewQueueService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 校园圈业务实现（独立表 campus_post）。
 *
 * 认证规则：仅 SysUser.certStatus == "CERTIFIED" 的用户可发帖、点赞、评论，学校取 certSchoolId。
 * 可见性：SCHOOL 本校可见 / ALL 全校园可见；列表按 onlySchool 控制是否跨校。
 * 点赞/评论使用独立表 campus_post_like / campus_post_comment（不复用绑 noteId 的笔记实现），
 * likeCount / commentCount 按真实记录数回写到 campus_post。作者信息按 userId 批量查 sys_user，避免 N+1。
 */
@Service
public class CampusPostServiceImpl implements CampusPostService {

    private final CampusPostMapper campusPostMapper;
    private final SysUserMapper sysUserMapper;
    private final CampusPostLikeMapper likeMapper;
    private final CampusPostCommentMapper commentMapper;
    private final ObjectMapper objectMapper;
    private final OperationLogService operationLogService;
    private final ContentReviewQueueService reviewQueueService;
    private final ApplicationEventPublisher eventPublisher;

    public CampusPostServiceImpl(CampusPostMapper campusPostMapper,
                                 SysUserMapper sysUserMapper,
                                 CampusPostLikeMapper likeMapper,
                                 CampusPostCommentMapper commentMapper,
                                 ObjectMapper objectMapper,
                                 OperationLogService operationLogService,
                                 ContentReviewQueueService reviewQueueService,
                                  ApplicationEventPublisher eventPublisher) {
        this.campusPostMapper = campusPostMapper;
        this.sysUserMapper = sysUserMapper;
        this.likeMapper = likeMapper;
        this.commentMapper = commentMapper;
        this.objectMapper = objectMapper;
        this.operationLogService = operationLogService;
        this.reviewQueueService = reviewQueueService;
        this.eventPublisher = eventPublisher;
    }

    @Override
    @Transactional
    public Long publish(Long userId, CampusPostCreateRequest request) {
        requireLogin(userId);
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "当前用户不存在");
        }
        if (!"CERTIFIED".equals(user.getCertStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅认证用户可在校园圈发帖");
        }
        Long schoolId = user.getCertSchoolId();
        if (schoolId == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "认证学校信息缺失，无法发帖");
        }

        CampusPost post = new CampusPost();
        post.setUserId(userId);
        post.setSchoolId(schoolId);
        post.setContent(request.getContent());
        post.setTitle(request.getTitle());
        post.setImageUrls(toJson(request.getImageUrls()));
        // 只接受 ALL 作为跨校可见；空值或非法值一律回落为本校可见
        post.setVisibility("ALL".equals(request.getVisibility()) ? "ALL" : "SCHOOL");
        // AI 优先自动审核：一律先 PENDING，事务提交后异步判定，判不准才进人工队列
        post.setAuditStatus("PENDING");
        post.setLikeCount(0);
        post.setCommentCount(0);
        post.setCreatedAt(LocalDateTime.now());
        post.setUpdatedAt(LocalDateTime.now());
        campusPostMapper.insert(post);
        operationLogService.record(userId, user.getUsername(),
                "校园圈", "发布校园帖", true, "帖子ID=" + post.getId());
        eventPublisher.publishEvent(new ContentReviewRequestedEvent("CAMPUS_POST", post.getId()));
        eventPublisher.publishEvent(new ContentReviewResultEvent("CAMPUS_POST", post.getId(), userId, post.getTitle(), "PENDING", null));
        return post.getId();
    }

    @Override
    @Transactional
    public CampusPostDTO update(Long userId, Long postId, CampusPostCreateRequest request) {
        requireLogin(userId);
        CampusPost post = campusPostMapper.selectById(postId);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        if (!Objects.equals(userId, post.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "只能编辑自己的帖子");
        }
        String content = request.getContent();
        if (content == null || content.isBlank()) {
            throw new BizException(ErrorCode.BAD_REQUEST, "内容不能为空");
        }
        post.setContent(content);
        post.setTitle(request.getTitle());
        post.setImageUrls(toJson(request.getImageUrls()));
        // 只接受 ALL 作为跨校可见；空值或非法值一律回落为本校可见（与 publish 口径一致）
        String finalVisibility = "ALL".equals(request.getVisibility()) ? "ALL" : "SCHOOL";
        post.setVisibility(finalVisibility);
        post.setUpdatedAt(LocalDateTime.now());
        campusPostMapper.updateById(post);
        SysUser author = post.getUserId() == null ? null : sysUserMapper.selectById(post.getUserId());
        return toDTO(post, author);
    }

    @Override
    public PageResult<CampusPostDTO> list(Long userId, Boolean onlySchool, int page, int size, Boolean mineOnly) {
        requireLogin(userId);
        SysUser user = sysUserMapper.selectById(userId);
        // 未认证 / 无学校用户：本校集合视为空（用不可能的 ID 防止 eq(null) 被 MyBatis-Plus 忽略）
        Long mySchoolId = (user == null || user.getCertSchoolId() == null) ? -1L : user.getCertSchoolId();
        Long authorId = userId;

        LambdaQueryWrapper<CampusPost> query = new LambdaQueryWrapper<>();
        // 只展示审核通过的帖子（老数据 audit_status 为 NULL 时同样可见）
        query.and(w -> w.eq(CampusPost::getAuditStatus, "APPROVED").or().isNull(CampusPost::getAuditStatus));
        if (Boolean.TRUE.equals(mineOnly)) {
            // 我的校园圈：仅本人发布的帖子（含待审核/已驳回，便于查看自己所有发帖）
            query.eq(CampusPost::getUserId, authorId);
        } else if (!Boolean.FALSE.equals(onlySchool)) {
            // 默认 true：本校帖子 + 本人发布的帖子（本校认证用户发的帖子归属学校本应与 mySchoolId 一致，
            // 兼容历史 school_id 异常数据，避免自己发的过审帖子在本校搜不到）
            query.and(w -> w.eq(CampusPost::getSchoolId, mySchoolId)
                    .or()
                    .eq(CampusPost::getUserId, authorId));
        } else {
            // false：本校全部帖子 + 外校 ALL 帖子
            query.and(w -> w.eq(CampusPost::getSchoolId, mySchoolId)
                    .or()
                    .eq(CampusPost::getVisibility, "ALL"));
        }
        query.orderByDesc(CampusPost::getCreatedAt);

        int safePage = page < 1 ? 1 : page;
        int safeSize = size < 1 ? 20 : Math.min(size, 200);
        Page<CampusPost> pageReq = new Page<>(safePage, safeSize);
        Page<CampusPost> result = campusPostMapper.selectPage(pageReq, query);
        List<CampusPost> posts = result.getRecords() == null ? Collections.emptyList() : result.getRecords();

        Map<Long, SysUser> authorMap = loadAuthors(posts);
        Set<Long> likedIds = loadLikedPostIds(userId, posts);
        Map<Long, Integer> likeCounts = loadLikeCounts(posts);
        Map<Long, Integer> commentCounts = loadCommentCounts(posts);
        List<CampusPostDTO> dtoList = new ArrayList<>(posts.size());
        for (CampusPost post : posts) {
            CampusPostDTO dto = toDTO(post, authorMap.get(post.getUserId()));
            dto.setIsLiked(likedIds.contains(post.getId()));
            dto.setLikeCount(likeCounts.getOrDefault(post.getId(), 0));
            dto.setCommentCount(commentCounts.getOrDefault(post.getId(), 0));
            dtoList.add(dto);
        }
        return PageResult.of(dtoList, result.getTotal(), safePage, safeSize);
    }

    @Override
    public CampusPostDTO getPostById(Long id, Long userId) {
        CampusPost post = campusPostMapper.selectById(id);
        if (post == null) {
            return null;
        }
        SysUser author = post.getUserId() == null ? null : sysUserMapper.selectById(post.getUserId());
        CampusPostDTO dto = toDTO(post, author);
        dto.setLikeCount(loadLikeCounts(Collections.singletonList(post)).getOrDefault(id, 0));
        dto.setCommentCount(loadCommentCounts(Collections.singletonList(post)).getOrDefault(id, 0));
        if (userId != null) {
            dto.setIsLiked(isLiked(userId, id));
        }
        return dto;
    }

    @Override
    @Transactional
    public void delete(Long userId, Long postId) {
        requireLogin(userId);
        CampusPost post = campusPostMapper.selectById(postId);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        if (!Objects.equals(userId, post.getUserId())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅作者本人可删除校园圈帖子");
        }
        // 独立表无 deleted 列，物理删除
        campusPostMapper.deleteById(postId);
        // 清理关联的点赞与评论，避免孤儿数据
        likeMapper.delete(new LambdaQueryWrapper<CampusPostLike>().eq(CampusPostLike::getPostId, postId));
        commentMapper.delete(new LambdaQueryWrapper<CampusPostComment>().eq(CampusPostComment::getPostId, postId));
    }

    @Override
    @Transactional
    public void like(Long userId, Long postId, boolean like) {
        requireCertified(userId);
        if (campusPostMapper.selectById(postId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        if (like) {
            Long exists = likeMapper.selectCount(new LambdaQueryWrapper<CampusPostLike>()
                    .eq(CampusPostLike::getPostId, postId)
                    .eq(CampusPostLike::getUserId, userId));
            if (exists == null || exists == 0) {
                CampusPostLike entity = new CampusPostLike();
                entity.setPostId(postId);
                entity.setUserId(userId);
                entity.setCreatedAt(LocalDateTime.now());
                try {
                    likeMapper.insert(entity);
                } catch (org.springframework.dao.DuplicateKeyException ignored) {
                    // 并发下唯一键冲突：视为幂等成功
                }
            }
        } else {
            likeMapper.delete(new LambdaQueryWrapper<CampusPostLike>()
                    .eq(CampusPostLike::getPostId, postId)
                    .eq(CampusPostLike::getUserId, userId));
        }
        refreshCounts(postId);
    }

    @Override
    @Transactional
    public CampusCommentDTO addComment(Long userId, Long postId, CampusCommentRequest request) {
        requireCertified(userId);
        if (campusPostMapper.selectById(postId) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        String content = request.getContent() == null ? "" : request.getContent().trim();
        String imageUrl = request.getImageUrl() == null ? null : request.getImageUrl().trim();
        if (content.isEmpty() && (imageUrl == null || imageUrl.isEmpty())) {
            throw new BizException(ErrorCode.BAD_REQUEST, "评论内容或图片不能同时为空");
        }
        Long parentId = request.getParentId();
        if (parentId != null) {
            CampusPostComment parent = commentMapper.selectOne(new LambdaQueryWrapper<CampusPostComment>()
                    .eq(CampusPostComment::getId, parentId)
                    .eq(CampusPostComment::getPostId, postId)
                    .eq(CampusPostComment::getDeleted, 0));
            if (parent == null) {
                throw new BizException(ErrorCode.BAD_REQUEST, "父评论不存在或不属于该帖子");
            }
        }
        CampusPostComment comment = new CampusPostComment();
        comment.setPostId(postId);
        comment.setUserId(userId);
        comment.setParentId(parentId);
        comment.setContent(content);
        comment.setImageUrl(imageUrl == null || imageUrl.isEmpty() ? null : imageUrl);
        comment.setDeleted(0);
        comment.setCreatedAt(LocalDateTime.now());
        commentMapper.insert(comment);
        refreshCounts(postId);
        // 回填当前用户昵称/头像（仅用于返回体展示，不落库）
        SysUser author = sysUserMapper.selectById(userId);
        return toCommentDTO(comment, author);
    }

    @Override
    public List<CampusCommentDTO> listComments(Long postId) {
        List<CampusPostComment> comments = commentMapper.selectList(new LambdaQueryWrapper<CampusPostComment>()
                .eq(CampusPostComment::getPostId, postId)
                .eq(CampusPostComment::getDeleted, 0)
                .orderByAsc(CampusPostComment::getCreatedAt));
        if (comments == null || comments.isEmpty()) {
            return new ArrayList<>();
        }
        Set<Long> userIds = comments.stream().map(CampusPostComment::getUserId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, SysUser> authorMap = new HashMap<>();
        if (!userIds.isEmpty()) {
            List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                    .in(SysUser::getId, userIds));
            if (users != null) {
                for (SysUser u : users) {
                    authorMap.put(u.getId(), u);
                }
            }
        }
        List<CampusCommentDTO> result = new ArrayList<>(comments.size());
        for (CampusPostComment c : comments) {
            result.add(toCommentDTO(c, authorMap.get(c.getUserId())));
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteComment(Long userId, Long postId, Long commentId) {
        requireLogin(userId);
        CampusPostComment comment = commentMapper.selectById(commentId);
        if (comment == null || !Objects.equals(comment.getPostId(), postId)) {
            throw new BizException(ErrorCode.NOT_FOUND, "评论不存在");
        }
        CampusPost post = campusPostMapper.selectById(postId);
        boolean postOwner = post != null && Objects.equals(userId, post.getUserId());
        if (!Objects.equals(userId, comment.getUserId()) && !postOwner) {
            throw new BizException(ErrorCode.FORBIDDEN, "无权删除该评论");
        }
        commentMapper.deleteById(commentId);
        // 一并删除楼中楼子评论，避免孤儿回复残留
        commentMapper.delete(new LambdaQueryWrapper<CampusPostComment>()
                .eq(CampusPostComment::getParentId, commentId));
        refreshCounts(postId);
    }

    /** 重新统计并按真实记录数回写 campus_post 的 like_count / comment_count */
    private void refreshCounts(Long postId) {
        Long likeCount = likeMapper.selectCount(new LambdaQueryWrapper<CampusPostLike>()
                .eq(CampusPostLike::getPostId, postId));
        Long commentCount = commentMapper.selectCount(new LambdaQueryWrapper<CampusPostComment>()
                .eq(CampusPostComment::getPostId, postId)
                .eq(CampusPostComment::getDeleted, 0));
        CampusPost update = new CampusPost();
        update.setId(postId);
        update.setLikeCount(likeCount == null ? 0 : likeCount.intValue());
        update.setCommentCount(commentCount == null ? 0 : commentCount.intValue());
        campusPostMapper.updateById(update);
    }

    /** 当前用户是否已点赞某帖子 */
    private boolean isLiked(Long userId, Long postId) {
        Long count = likeMapper.selectCount(new LambdaQueryWrapper<CampusPostLike>()
                .eq(CampusPostLike::getPostId, postId)
                .eq(CampusPostLike::getUserId, userId));
        return count != null && count > 0;
    }

    /** 批量查询当前用户已点赞的帖子 id 集合，避免逐条查询的 N+1 */
    private Set<Long> loadLikedPostIds(Long userId, List<CampusPost> posts) {
        Set<Long> result = new HashSet<>();
        if (userId == null || posts == null || posts.isEmpty()) {
            return result;
        }
        List<Long> postIds = posts.stream().map(CampusPost::getId)
                .filter(Objects::nonNull).distinct().toList();
        if (postIds.isEmpty()) {
            return result;
        }
        List<CampusPostLike> likes = likeMapper.selectList(new LambdaQueryWrapper<CampusPostLike>()
                .eq(CampusPostLike::getUserId, userId)
                .in(CampusPostLike::getPostId, postIds));
        if (likes != null) {
            for (CampusPostLike like : likes) {
                result.add(like.getPostId());
            }
        }
        return result;
    }

    /** 批量按真实点赞记录统计帖子点赞数，避免依赖可能过期的冗余列 */
    private Map<Long, Integer> loadLikeCounts(List<CampusPost> posts) {
        Map<Long, Integer> result = new HashMap<>();
        if (posts == null || posts.isEmpty()) return result;
        List<Long> ids = posts.stream().map(CampusPost::getId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return result;
        List<CampusPostLike> likes = likeMapper.selectList(new LambdaQueryWrapper<CampusPostLike>()
                .in(CampusPostLike::getPostId, ids));
        if (likes != null) {
            for (CampusPostLike like : likes) {
                result.merge(like.getPostId(), 1, Integer::sum);
            }
        }
        return result;
    }

    /** 批量按真实未删除评论记录统计帖子评论数，避免依赖可能过期的冗余列 */
    private Map<Long, Integer> loadCommentCounts(List<CampusPost> posts) {
        Map<Long, Integer> result = new HashMap<>();
        if (posts == null || posts.isEmpty()) return result;
        List<Long> ids = posts.stream().map(CampusPost::getId).filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) return result;
        List<CampusPostComment> comments = commentMapper.selectList(new LambdaQueryWrapper<CampusPostComment>()
                .in(CampusPostComment::getPostId, ids)
                .eq(CampusPostComment::getDeleted, 0));
        if (comments != null) {
            for (CampusPostComment comment : comments) {
                result.merge(comment.getPostId(), 1, Integer::sum);
            }
        }
        return result;
    }

    /** 评论实体 -> DTO */
    private CampusCommentDTO toCommentDTO(CampusPostComment c, SysUser author) {
        CampusCommentDTO dto = new CampusCommentDTO();
        dto.setId(c.getId());
        dto.setPostId(c.getPostId());
        dto.setUserId(c.getUserId());
        dto.setParentId(c.getParentId());
        dto.setContent(c.getContent());
        dto.setImageUrl(c.getImageUrl());
        dto.setCreatedAt(c.getCreatedAt() == null ? null : c.getCreatedAt().toString());
        if (author != null) {
            dto.setAuthorNickname(author.getNickname());
            dto.setAuthorAvatar(author.getAvatar());
        }
        return dto;
    }

    /** 校验当前用户为学校认证用户，否则禁止点赞/评论 */
    private void requireCertified(Long userId) {
        requireLogin(userId);
        SysUser user = sysUserMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "当前用户不存在");
        }
        if (!"CERTIFIED".equals(user.getCertStatus())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅学校认证用户可点赞和评论校园圈帖子");
        }
    }

    /** 单条帖子 -> DTO 的字段转换；author 可为 null（作者不存在时不回填昵称/头像） */
    private CampusPostDTO toDTO(CampusPost post, SysUser author) {
        CampusPostDTO dto = new CampusPostDTO();
        dto.setId(post.getId());
        dto.setUserId(post.getUserId());
        dto.setSchoolId(post.getSchoolId());
        dto.setContent(post.getContent());
        dto.setTitle(post.getTitle());
        dto.setImageUrls(parseJson(post.getImageUrls()));
        dto.setVisibility(post.getVisibility());
        dto.setLikeCount(post.getLikeCount() == null ? 0 : post.getLikeCount());
        dto.setCommentCount(post.getCommentCount() == null ? 0 : post.getCommentCount());
        dto.setCreatedAt(post.getCreatedAt() == null ? null : post.getCreatedAt().toString());
        if (author != null) {
            dto.setAuthorAvatar(author.getAvatar());
            String nickname = author.getNickname();
            if (nickname == null || nickname.isBlank()) {
                nickname = author.getUsername();
            }
            dto.setAuthorNickname(nickname);
        }
        dto.setIsLiked(false);
        return dto;
    }

    /** 按 userId 去重后一次批量查询作者，避免逐条 selectById 的 N+1 */
    private Map<Long, SysUser> loadAuthors(List<CampusPost> posts) {
        Map<Long, SysUser> map = new HashMap<>();
        if (posts == null || posts.isEmpty()) {
            return map;
        }
        List<Long> userIds = posts.stream().map(CampusPost::getUserId)
                .filter(Objects::nonNull).distinct().toList();
        if (userIds.isEmpty()) {
            return map;
        }
        List<SysUser> users = sysUserMapper.selectList(new LambdaQueryWrapper<SysUser>()
                .in(SysUser::getId, userIds));
        if (users != null) {
            for (SysUser user : users) {
                map.put(user.getId(), user);
            }
        }
        return map;
    }

    private String toJson(List<String> urls) {
        if (urls == null || urls.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(urls);
        } catch (JsonProcessingException e) {
            throw new BizException(ErrorCode.BAD_REQUEST, "图片地址序列化失败");
        }
    }

    private List<String> parseJson(String json) {
        if (json == null || json.isBlank()) {
            return new ArrayList<>();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            return new ArrayList<>();
        }
    }

    @Override
    @Transactional
    public void auditPost(Long operatorId, Long postId, String decision) {
        SysUser operator = operatorId == null ? null : sysUserMapper.selectById(operatorId);
        if (operator == null || !"ADMIN".equals(operator.getRole())) {
            throw new BizException(ErrorCode.FORBIDDEN, "仅管理员可审核校园帖");
        }
        String d = decision == null ? "" : decision.trim().toUpperCase();
        if (!"APPROVED".equals(d) && !"REJECTED".equals(d)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "审核结论必须是 APPROVED / REJECTED");
        }
        CampusPost post = campusPostMapper.selectById(postId);
        if (post == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在");
        }
        post.setAuditStatus(d);
        post.setUpdatedAt(LocalDateTime.now());
        campusPostMapper.updateById(post);
        reviewQueueService.remove("CAMPUS_POST", postId);
        operationLogService.record(operatorId, operator.getUsername(),
                "内容审核", "审核校园帖", true, "帖子ID=" + postId + "，结论=" + d);
    }

    private void requireLogin(Long userId) {
        if (userId == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED, "请先登录");
        }
    }
}
