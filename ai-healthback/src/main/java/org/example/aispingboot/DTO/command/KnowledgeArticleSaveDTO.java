package org.example.aispingboot.DTO.command;

import lombok.Data;

/**
 * 知识文章新增/修改请求体（JSON 提交）
 */
@Data
public class KnowledgeArticleSaveDTO {
    // 文章ID（前端上传封面时生成的UUID，可为空）
    private String id;

    // 文章标题
    private String title;

    // 文章内容
    private String content;

    // 封面图片
    private String coverImage;

    // 所属分类
    private Long categoryId;

    // 文章摘要
    private String summary;

    // 标签（逗号分隔）
    private String tags;
}
