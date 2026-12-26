package com.edushare.note.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;
import java.util.List;

/** PUT /api/v1/notes/{id} 修改笔记（产生新版本） */
@Data
public class NoteUpdateRequest {
    @NotBlank private String title;
    private String content;
    /** 话题/标签列表 */
    private List<String> topics;
    /** 编辑时分享开关：true 转公开并进入审核，false 撤回为私有；null 表示不改（兼容旧客户端） */
    private Boolean share;
}
