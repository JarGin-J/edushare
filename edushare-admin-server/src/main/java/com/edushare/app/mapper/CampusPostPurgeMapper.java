package com.edushare.app.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * 校园圈帖子物理清理 Mapper。
 * 不继承 BaseMapper，使用原生 DELETE 彻底移除帖子及其关联记录，
 * 避免全局 logic-delete-field 把 campus_post_comment.delete 变成 UPDATE 而非物理删除。
 */
@Mapper
public interface CampusPostPurgeMapper {

    /** 物理删除 campus_post_like 中该帖子的点赞记录。 */
    @Delete("DELETE FROM campus_post_like WHERE post_id = #{postId}")
    int deleteLikesByPostId(@Param("postId") Long postId);

    /** 物理删除 campus_post_comment 中该帖子的评论记录。 */
    @Delete("DELETE FROM campus_post_comment WHERE post_id = #{postId}")
    int deleteCommentsByPostId(@Param("postId") Long postId);

    /** 物理删除 campus_post 本身。 */
    @Delete("DELETE FROM campus_post WHERE id = #{postId}")
    int deletePostById(@Param("postId") Long postId);
}
