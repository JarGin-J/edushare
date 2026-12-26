package com.edushare.learningpass.chaoxing.dto;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * 学习通课程抓取的统一 JSON 输出。
 */
@Data
public class ChaoxingCourseResult {

    /** 是否成功 */
    private boolean success;

    /** 说明信息（失败原因、提示等） */
    private String message;

    /** 课程总数 */
    private int total;

    /** 文件夹层级（保留原始目录关系） */
    private List<ChaoxingFolderDTO> folders = new ArrayList<>();

    /** 扁平课程列表（已按三键去重） */
    private List<ChaoxingCourseDTO> courses = new ArrayList<>();

    /**
     * 构造一个失败结果。
     */
    public static ChaoxingCourseResult fail(String message) {
        ChaoxingCourseResult result = new ChaoxingCourseResult();
        result.setSuccess(false);
        result.setMessage(message);
        return result;
    }
}
