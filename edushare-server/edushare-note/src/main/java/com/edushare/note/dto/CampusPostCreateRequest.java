package com.edushare.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

/** POST /api/v1/campus/posts 发帖请求 */
@Data
public class CampusPostCreateRequest {

    @NotBlank(message = "内容不能为空")
    @Size(max = 2000, message = "内容最多 2000 字")
    private String content;
    /** 帖子标题，可选，最多 200 字 */
    @Size(max = 200, message = "标题最多 200 字")
    private String title;
    /** 图片 URL 列表，可选 */
    private List<String> imageUrls;
    /** 可见范围：SCHOOL 本校可见 / ALL 全校园可见，缺省 SCHOOL */
    private String visibility;
}
