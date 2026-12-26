package com.edushare.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 课程群体分析结果表 ai_course_insight */
@Data
@TableName("ai_course_insight")
public class AiCourseInsight {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("offering_id")
    private Long offeringId;
    @TableField("participant_count")
    private Integer participantCount;
    @TableField("note_count")
    private Integer noteCount;
    /** 有效独立学生样本数（教学分析样本公平口径） */
    @TableField("effective_sample_count")
    private Integer effectiveSampleCount = 0;
    /** 学习反馈人数 */
    @TableField("feedback_count")
    private Integer feedbackCount = 0;
    /** 数据来源口径：PUBLIC_NOTES / MASTERY_FEEDBACK / MIXED */
    @TableField("data_source")
    private String dataSource = "PUBLIC_NOTES";
    /** 匿名化聚合结果（CourseInsight JSON） */
    @TableField("result_json")
    private String resultJson;
    @TableField("generated_at")
    private LocalDateTime generatedAt;
}
