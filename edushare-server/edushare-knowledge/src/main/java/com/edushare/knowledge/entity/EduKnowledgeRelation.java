package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

/** 知识点关联表 edu_knowledge_relation */
@Data
@TableName("edu_knowledge_relation")
public class EduKnowledgeRelation {
    @TableId(type = IdType.AUTO) private Long id;
    @TableField("from_kp_id") private Long fromKpId;
    @TableField("to_kp_id") private Long toKpId;
    private String relation;
}
