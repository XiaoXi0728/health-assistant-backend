package org.example.aispingboot.service;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.response.UserFavoriteResponseDTO;
import org.example.aispingboot.entity.KnowledgeArticle;
import org.example.aispingboot.entity.KnowledgeCategory;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.entity.UserFavorite;
import org.example.aispingboot.mapper.KnowledgeArticleMapper;
import org.example.aispingboot.mapper.KnowledgeCategoryMapper;
import org.example.aispingboot.mapper.UserFavoriteMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
public class UserFavoriteService {
    @Autowired
    private UserFavoriteMapper userFavoriteMapper;

    @Autowired
    private KnowledgeArticleMapper knowledgeArticleMapper;

    @Autowired
    private KnowledgeCategoryMapper knowledgeCategoryMapper;

    @Autowired
    private UserMapper userMapper;

    // 收藏文章：文章不存在返回 false；已收藏时直接返回 true（幂等）
    public boolean addFavorite(Long userId, String articleId) {
        if(StrUtil.isBlank(articleId) || knowledgeArticleMapper.selectById(articleId) == null) {
            return false;
        }
        if(isFavorited(userId, articleId)) {
            return true;
        }
        UserFavorite favorite = new UserFavorite();
        favorite.setUserId(userId);
        favorite.setArticleId(articleId);
        favorite.setCreatedAt(LocalDateTime.now());
        userFavoriteMapper.insert(favorite);
        return true;
    }

    // 取消收藏，未收藏过返回 false
    public boolean removeFavorite(Long userId, String articleId) {
        return userFavoriteMapper.delete(favoriteWrapper(userId, articleId)) > 0;
    }

    // 当前用户是否已收藏该文章
    public boolean isFavorited(Long userId, String articleId) {
        return userFavoriteMapper.selectCount(favoriteWrapper(userId, articleId)) > 0;
    }

    // 我的收藏分页（按收藏时间倒序）
    public Page<UserFavoriteResponseDTO> pageFavorites(Long userId, Long currentPage, Long size) {
        long pageNo = currentPage == null || currentPage < 1 ? 1 : currentPage;
        long pageSize = size == null || size < 1 ? 5 : size;
        Page<UserFavorite> page = new Page<>(pageNo, pageSize);

        LambdaQueryWrapper<UserFavorite> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserFavorite::getUserId, userId)
                .orderByDesc(UserFavorite::getCreatedAt)
                .orderByDesc(UserFavorite::getId);
        userFavoriteMapper.selectPage(page, queryWrapper);

        List<UserFavorite> favorites = page.getRecords();
        List<UserFavoriteResponseDTO> records = new ArrayList<>();
        if(!favorites.isEmpty()) {
            Map<String, KnowledgeArticle> articleMap = getArticleMap(favorites);
            Map<Long, String> categoryNameMap = getCategoryNameMap(articleMap);
            Map<Long, String> authorNameMap = getAuthorNameMap(articleMap);
            for (UserFavorite favorite : favorites) {
                KnowledgeArticle article = articleMap.get(favorite.getArticleId());
                if(article == null) {
                    continue;
                }
                UserFavoriteResponseDTO dto = new UserFavoriteResponseDTO();
                dto.setId(favorite.getId());
                dto.setArticleId(favorite.getArticleId());
                dto.setTitle(article.getTitle());
                dto.setSummary(article.getSummary());
                dto.setCategoryName(categoryNameMap.get(article.getCategoryId()));
                dto.setAuthorName(authorNameMap.get(article.getAuthorId()));
                dto.setCoverImage(article.getCoverImage());
                dto.setReadCount(article.getReadCount());
                dto.setFavoritedAt(favorite.getCreatedAt());
                dto.setPublishedAt(article.getPublishedAt());
                records.add(dto);
            }
        }

        Page<UserFavoriteResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    // 用户+文章 的查询条件
    private LambdaQueryWrapper<UserFavorite> favoriteWrapper(Long userId, String articleId) {
        LambdaQueryWrapper<UserFavorite> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getArticleId, articleId);
        return queryWrapper;
    }

    // 批量取收藏对应的文章
    private Map<String, KnowledgeArticle> getArticleMap(List<UserFavorite> favorites) {
        List<String> articleIds = new ArrayList<>();
        for (UserFavorite favorite : favorites) {
            articleIds.add(favorite.getArticleId());
        }
        Map<String, KnowledgeArticle> articleMap = new HashMap<>();
        for (KnowledgeArticle article : knowledgeArticleMapper.selectBatchIds(articleIds)) {
            articleMap.put(article.getId(), article);
        }
        return articleMap;
    }

    // 批量取分类名称
    private Map<Long, String> getCategoryNameMap(Map<String, KnowledgeArticle> articleMap) {
        List<Long> categoryIds = new ArrayList<>();
        for (KnowledgeArticle article : articleMap.values()) {
            if(article.getCategoryId() != null) {
                categoryIds.add(article.getCategoryId());
            }
        }
        Map<Long, String> categoryNameMap = new HashMap<>();
        if(categoryIds.isEmpty()) {
            return categoryNameMap;
        }
        for (KnowledgeCategory category : knowledgeCategoryMapper.selectBatchIds(categoryIds)) {
            categoryNameMap.put(category.getId(), category.getCategoryName());
        }
        return categoryNameMap;
    }

    // 批量取作者名称（昵称为空时用用户名）
    private Map<Long, String> getAuthorNameMap(Map<String, KnowledgeArticle> articleMap) {
        List<Long> authorIds = new ArrayList<>();
        for (KnowledgeArticle article : articleMap.values()) {
            if(article.getAuthorId() != null) {
                authorIds.add(article.getAuthorId());
            }
        }
        Map<Long, String> authorNameMap = new HashMap<>();
        if(authorIds.isEmpty()) {
            return authorNameMap;
        }
        for (User user : userMapper.selectBatchIds(authorIds)) {
            authorNameMap.put(user.getId(), StrUtil.isBlank(user.getNickname()) ? user.getUsername() : user.getNickname());
        }
        return authorNameMap;
    }
}
