package com.edushare.app.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.edushare.common.exception.BizException;
import com.edushare.common.exception.ErrorCode;
import com.edushare.common.response.Result;
import com.edushare.course.entity.EduCourse;
import com.edushare.course.entity.EduCourseOffering;
import com.edushare.course.mapper.EduCourseMapper;
import com.edushare.course.mapper.EduCourseOfferingMapper;
import com.edushare.note.entity.CampusPost;
import com.edushare.note.entity.CampusPostComment;
import com.edushare.note.entity.CampusPostLike;
import com.edushare.note.entity.EduNote;
import com.edushare.note.entity.EduNoteComment;
import com.edushare.note.entity.EduNoteLike;
import com.edushare.note.mapper.CampusPostCommentMapper;
import com.edushare.note.mapper.CampusPostLikeMapper;
import com.edushare.note.mapper.CampusPostMapper;
import com.edushare.note.mapper.EduNoteCommentMapper;
import com.edushare.note.mapper.EduNoteLikeMapper;
import com.edushare.note.mapper.EduNoteMapper;
import com.edushare.storage.service.StorageService;
import com.edushare.system.dto.PublicSharePayload;
import com.edushare.system.entity.SysUser;
import com.edushare.system.mapper.SysUserMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * App 分享到 App 外的公开只读快照接口（匿名可访问）。
 * 仅返回已审核通过的共享笔记 / 校园帖子，不暴露私有内容、账号信息或写操作。
 * 图片 COS 私有桶签名 URL 由后端按分享链接重签为 30 天有效，外部浏览器直接可见。
 */
@Tag(name = "公开分享", description = "App 分享链接的只读内容快照")
@RestController
@RequestMapping("/api/v1/public/share")
public class PublicShareController {

    private static final long SHARE_IMAGE_EXPIRE_SECONDS = 30L * 24 * 3600;

    private final EduNoteMapper noteMapper;
    private final EduNoteLikeMapper noteLikeMapper;
    private final EduNoteCommentMapper noteCommentMapper;
    private final CampusPostMapper campusPostMapper;
    private final CampusPostLikeMapper campusPostLikeMapper;
    private final CampusPostCommentMapper campusPostCommentMapper;
    private final SysUserMapper userMapper;
    private final EduCourseOfferingMapper offeringMapper;
    private final EduCourseMapper courseMapper;
    private final StorageService storageService;

    public PublicShareController(EduNoteMapper noteMapper,
                                 EduNoteLikeMapper noteLikeMapper,
                                 EduNoteCommentMapper noteCommentMapper,
                                 CampusPostMapper campusPostMapper,
                                 CampusPostLikeMapper campusPostLikeMapper,
                                 CampusPostCommentMapper campusPostCommentMapper,
                                 SysUserMapper userMapper,
                                 EduCourseOfferingMapper offeringMapper,
                                 EduCourseMapper courseMapper,
                                 StorageService storageService) {
        this.noteMapper = noteMapper;
        this.noteLikeMapper = noteLikeMapper;
        this.noteCommentMapper = noteCommentMapper;
        this.campusPostMapper = campusPostMapper;
        this.campusPostLikeMapper = campusPostLikeMapper;
        this.campusPostCommentMapper = campusPostCommentMapper;
        this.userMapper = userMapper;
        this.offeringMapper = offeringMapper;
        this.courseMapper = courseMapper;
        this.storageService = storageService;
    }

    @Operation(summary = "获取公开分享快照（匿名只读）")
    @GetMapping("/{type}/{id}")
    public Result<PublicSharePayload> get(@PathVariable String type, @PathVariable Long id) {
        String t = type == null ? "" : type.trim().toUpperCase();
        if ("NOTE".equals(t)) {
            return Result.ok(note(id));
        }
        if ("CAMPUS_POST".equals(t) || "CAMPUS".equals(t)) {
            return Result.ok(campusPost(id));
        }
        throw new BizException(ErrorCode.BAD_REQUEST, "不支持的分享类型");
    }

    private PublicSharePayload note(Long id) {
        EduNote note = noteMapper.selectById(id);
        if (note == null || (note.getDeleted() != null && note.getDeleted() == 1)
                || !"SHARED".equals(note.getVisibility()) || !"APPROVED".equals(note.getAuditStatus())) {
            throw new BizException(ErrorCode.NOT_FOUND, "笔记不存在或未公开");
        }
        PublicSharePayload dto = new PublicSharePayload();
        dto.setType("NOTE");
        dto.setId(note.getId());
        dto.setTitle(note.getTitle());
        dto.setContent(note.getContent());
        dto.setTopics(note.getTopics());
        dto.setCreatedAt(note.getCreatedAt());
        SysUser author = note.getUserId() == null ? null : userMapper.selectById(note.getUserId());
        dto.setAuthorName(author == null ? null : (author.getNickname() != null && !author.getNickname().isBlank()
                ? author.getNickname() : author.getUsername()));
        dto.setAuthorAvatar(author == null ? null : author.getAvatar());
        if (note.getOfferingId() != null) {
            EduCourseOffering offering = offeringMapper.selectById(note.getOfferingId());
            if (offering != null && offering.getCourseId() != null) {
                EduCourse course = courseMapper.selectById(offering.getCourseId());
                dto.setCourseName(course == null ? null : course.getCourseName());
            }
        }
        Long likeCount = noteLikeMapper.selectCount(new LambdaQueryWrapper<EduNoteLike>()
                .eq(EduNoteLike::getNoteId, id));
        dto.setLikeCount(likeCount == null ? 0 : likeCount.intValue());
        Long commentCount = noteCommentMapper.selectCount(new LambdaQueryWrapper<EduNoteComment>()
                .eq(EduNoteComment::getNoteId, id)
                .eq(EduNoteComment::getDeleted, 0));
        dto.setCommentCount(commentCount == null ? 0 : commentCount.intValue());
        dto.setImageUrls(resignImages(extractAttachmentImageUrls(note.getContent()), note.getUserId()));
        return dto;
    }

    private PublicSharePayload campusPost(Long id) {
        CampusPost post = campusPostMapper.selectById(id);
        if (post == null || !("APPROVED".equals(post.getAuditStatus()) || post.getAuditStatus() == null)) {
            throw new BizException(ErrorCode.NOT_FOUND, "帖子不存在或未公开");
        }
        PublicSharePayload dto = new PublicSharePayload();
        dto.setType("CAMPUS_POST");
        dto.setId(post.getId());
        dto.setTitle(post.getTitle());
        dto.setContent(post.getContent());
        dto.setCreatedAt(post.getCreatedAt());
        SysUser author = post.getUserId() == null ? null : userMapper.selectById(post.getUserId());
        dto.setAuthorName(author == null ? null : (author.getNickname() != null && !author.getNickname().isBlank()
                ? author.getNickname() : author.getUsername()));
        dto.setAuthorAvatar(author == null ? null : author.getAvatar());
        Long likeCount = campusPostLikeMapper.selectCount(new LambdaQueryWrapper<CampusPostLike>()
                .eq(CampusPostLike::getPostId, id));
        Long commentCount = campusPostCommentMapper.selectCount(new LambdaQueryWrapper<CampusPostComment>()
                .eq(CampusPostComment::getPostId, id)
                .eq(CampusPostComment::getDeleted, 0));
        dto.setLikeCount(likeCount == null ? 0 : likeCount.intValue());
        dto.setCommentCount(commentCount == null ? 0 : commentCount.intValue());
        dto.setImageUrls(resignImages(parseJsonList(post.getImageUrls()), post.getUserId()));
        return dto;
    }

    /** 对齐 Android AttachmentCodec / Web utils.js：从 EDS_ATTACH 附件标记解析图片 URL。 */
    @SuppressWarnings("unchecked")
    private List<String> extractAttachmentImageUrls(String content) {
        List<String> urls = new ArrayList<>();
        if (content == null || content.isBlank()) return urls;
        String s = content;
        int start = s.lastIndexOf("<!--EDS_ATTACH:");
        if (start >= 0) {
            int end = s.indexOf("-->", start + 15);
            if (end > start) {
                try {
                    String json = new String(java.util.Base64.getDecoder().decode(s.substring(start + 15, end).trim()),
                            java.nio.charset.StandardCharsets.UTF_8);
                    List<Object> items = new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, List.class);
                    if (items != null) {
                        for (Object item : items) {
                            if (!(item instanceof java.util.Map)) continue;
                            java.util.Map<String, Object> m = (java.util.Map<String, Object>) item;
                            Object url = m.get("url");
                            Object isImg = m.get("isImage");
                            if (url != null && !String.valueOf(url).isBlank() && !Boolean.FALSE.equals(isImg)) {
                                urls.add(String.valueOf(url));
                            }
                        }
                    }
                } catch (Exception ignored) {
                }
                s = s.substring(0, start);
            }
        }
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("!\\[[^\\]]*\\]\\((https?://[^\\s)]+)\\)")
                .matcher(s);
        while (m.find()) urls.add(m.group(1));
        return urls;
    }

    private List<String> parseJsonList(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return new com.fasterxml.jackson.databind.ObjectMapper().readValue(json, List.class);
        } catch (Exception e) {
            return List.of();
        }
    }

    /** 为 App 外浏览器重签图片 URL（30 天有效），失败时保留原 URL。 */
    private List<String> resignImages(List<String> urls, Long operatorId) {
        if (urls == null || urls.isEmpty()) return urls;
        Long op = operatorId == null ? 1L : operatorId;
        return urls.stream().map(u -> {
            try {
                return storageService.resignUrl(op, u, SHARE_IMAGE_EXPIRE_SECONDS);
            } catch (Exception e) {
                return u;
            }
        }).collect(Collectors.toList());
    }
}