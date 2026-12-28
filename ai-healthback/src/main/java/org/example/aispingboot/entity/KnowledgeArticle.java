package org.example.aispingboot.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识文章实体类
 */
@Data
@TableName("knowledge_article")
public class KnowledgeArticle {
    // 文章ID
    @TableId(type = IdType.INPUT)
    private String id;

    // 分类ID
    @TableField("category_id")
    private Long categoryId;

    // 标题
    private String title;

    // 摘要
    private String summary;

    // 正文
    private String content;

    // 封面图
    @TableField("cover_image")
    private String coverImage;

    // 标签
    private String tags;

    // 作者ID
    @TableField("author_id")
    private Long authorId;

    // 阅读数
    @TableField("read_count")
    private Integer readCount;

    // 状态
    private Integer status;

    // 发布时间
    @TableField("published_at")
    private LocalDateTime publishedAt;

    // 创建时间
    @TableField("created_at")
    private LocalDateTime createdAt;

    // 更新时间
    @TableField("updated_at")
    private LocalDateTime updatedAt;
}
