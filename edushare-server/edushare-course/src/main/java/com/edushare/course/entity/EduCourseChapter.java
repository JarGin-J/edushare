package com.edushare.course.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 课程章节表 edu_course_chapter */
@Data
@TableName("edu_course_chapter")
public class EduCourseChapter {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("offering_id")
    private Long offeringId;
    @TableField("chapter_name")
    private String chapterName;
    @TableField("sort_order")
    private Integer sortOrder;
}
