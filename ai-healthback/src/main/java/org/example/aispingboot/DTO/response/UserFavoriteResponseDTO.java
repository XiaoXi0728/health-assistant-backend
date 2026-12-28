package org.example.aispingboot.DTO.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 我的收藏列表项响应
 */
@Data
public class UserFavoriteResponseDTO {
    // 收藏ID
    private Long id;

    // 文章ID
    private String articleId;

    // 文章标题
    private String title;

    // 文章摘要
    private String summary;

    // 分类名称
    private String categoryName;

    // 作者名称
    private String authorName;

    // 封面图
    private String coverImage;

    // 阅读数
    private Integer readCount;

    // 收藏时间
    private LocalDateTime favoritedAt;

    // 文章发布时间
    private LocalDateTime publishedAt;
}
