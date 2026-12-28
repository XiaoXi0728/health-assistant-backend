package org.example.aispingboot.DTO.command;

import lombok.Data;

/**
 * 知识文章列表查询参数
 */
@Data
public class KnowledgeArticleQueryDTO {
    // 文章标题（模糊匹配）
    private String title;

    // 分类ID
    private Long categoryId;

    // 状态
    private Integer status;

    // 作者名称（模糊匹配，昵称或用户名）
    private String authorName;

    // 排序字段
    private String sortField;

    // 排序方向
    private String sortDirection;

    // 当前页
    private Integer currentPage;

    // 每页条数
    private Integer size;
}
