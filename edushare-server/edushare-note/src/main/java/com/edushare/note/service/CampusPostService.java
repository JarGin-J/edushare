package com.edushare.note.service;

import com.edushare.common.page.PageResult;
import com.edushare.note.dto.CampusCommentDTO;
import com.edushare.note.dto.CampusCommentRequest;
import com.edushare.note.dto.CampusPostCreateRequest;
import com.edushare.note.dto.CampusPostDTO;

import java.util.List;

/** 校园圈业务契约（独立表 campus_post，发帖/列表/删除/点赞/评论） */
public interface CampusPostService {

    /** 仅认证用户（certStatus=CERTIFIED）可发帖，学校取 certSchoolId */
    Long publish(Long userId, CampusPostCreateRequest request);

    /** 编辑校园圈帖子，仅作者本人可编辑，返回更新后的帖子 */
    CampusPostDTO update(Long userId, Long postId, CampusPostCreateRequest request);

    /**
     * 帖子列表，按 created_at desc 分页。
     * onlySchool=true（默认）：仅本校帖子（含本校 SCHOOL / ALL）；
     * onlySchool=false：本校全部帖子 + 外校 visibility=ALL 的帖子。
     */
    PageResult<CampusPostDTO> list(Long userId, Boolean onlySchool, int page, int size, Boolean mineOnly);

    /** 按 id 查单条帖子详情；返回 null 表示帖子不存在。userId 用于回填当前用户是否已点赞 */
    CampusPostDTO getPostById(Long id, Long userId);

    /** 仅作者本人可删，物理删除 */
    void delete(Long userId, Long postId);

    /** 点赞 / 取消点赞（仅认证用户），like=true 点赞、false 取消 */
    void like(Long userId, Long postId, boolean like);

    /** 发表评论（仅认证用户，支持楼中楼 parentId） */
    CampusCommentDTO addComment(Long userId, Long postId, CampusCommentRequest request);

    /** 评论列表（扁平，带 parentId 由前端组装楼中楼），回填作者昵称头像 */
    List<CampusCommentDTO> listComments(Long postId);
    /** 删除评论：评论作者本人或帖子作者可删 */
    void deleteComment(Long userId, Long postId, Long commentId);

    /** B 端审核固化：把校园帖状态改为 APPROVED / REJECTED（仅管理员） */
    void auditPost(Long operatorId, Long postId, String decision);
}
