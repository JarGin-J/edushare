package com.edushare.learningpass.chaoxing.dto;

import lombok.Data;
import java.util.ArrayList;
import java.util.List;

/**
 * 学习通课程文件夹节点，保留原始目录层级。
 *
 * <p>注意：文件夹内部课程的具体请求协议尚未经 HAR 证实，
 * 因此本结构先支持"根目录课程 + 子文件夹层级"的表达，
 * 递归抓取逻辑待实际抓包确认后补齐。</p>
 */
@Data
public class ChaoxingFolderDTO {

    /** 文件夹 ID（根目录为 0） */
    private String folderId;

    /** 文件夹名称 */
    private String folderName;

    /** 父文件夹 ID */
    private String parentFolderId;

    /** 子文件夹 */
    private List<ChaoxingFolderDTO> children = new ArrayList<>();

    /** 本文件夹下的课程 */
    private List<ChaoxingCourseDTO> courses = new ArrayList<>();
}
