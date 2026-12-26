package com.edushare.knowledge.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/** 笔记-知识点关联表 edu_note_knowledge（知识入库时读取来源笔记的知识点） */
@Data
@TableName("edu_note_knowledge")
public class EduNoteKnowledge {
    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("note_id")
    private Long noteId;
    @TableField("knowledge_point_id")
    private Long knowledgePointId;
}
