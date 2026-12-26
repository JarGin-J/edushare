package com.edushare.system.dto;

import lombok.Data;

/** 学校候选（OCR 未唯一匹配时返回，让用户选择） */
@Data
public class SchoolCandidate {
    private Long id;
    private String schoolName;
    private String schoolCode;

    public SchoolCandidate() {}
    public SchoolCandidate(Long id, String schoolName, String schoolCode) {
        this.id = id;
        this.schoolName = schoolName;
        this.schoolCode = schoolCode;
    }
}
