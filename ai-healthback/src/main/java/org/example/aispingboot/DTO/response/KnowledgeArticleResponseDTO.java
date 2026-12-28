package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 知识文章列表项响应
 */
@Data
public class KnowledgeArticleResponseDTO {
    // 文章ID
    private String id;

    // 分类ID
    private Long categoryId;

    // 分类名称
    private String categoryName;

    // 标题
    private String title;

    // 摘要
    private String summary;

    // 封面图
    private String coverImage;

    // 标签
    private String tags;

    // 标签数组（前端标签选择器与标签展示使用）
    private List<String> tagArray;

    // 作者ID
    private Long authorId;

    // 作者名称
    private String authorName;

    // 正文（仅详情接口返回）
    private String content;

    // 阅读数
    private Integer readCount;

    // 状态
    private Integer status;

    // 发布时间
    private LocalDateTime publishedAt;

    // 创建时间
    private LocalDateTime createdAt;

    // 更新时间
    private LocalDateTime updatedAt;
}
