package org.example.aispingboot.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.KnowledgeArticleQueryDTO;
import org.example.aispingboot.DTO.response.KnowledgeArticleResponseDTO;
import org.example.aispingboot.entity.KnowledgeArticle;
import org.example.aispingboot.entity.KnowledgeCategory;
import org.example.aispingboot.entity.User;
import org.example.aispingboot.mapper.KnowledgeArticleMapper;
import org.example.aispingboot.mapper.KnowledgeCategoryMapper;
import org.example.aispingboot.mapper.UserMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class KnowledgeArticleService {
    // 允许排序的字段（防止SQL注入）
    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "read_count", "published_at", "created_at", "updated_at", "title"
    );

    @Autowired
    private KnowledgeArticleMapper knowledgeArticleMapper;

    @Autowired
    private KnowledgeCategoryMapper knowledgeCategoryMapper;

    @Autowired
    private UserMapper userMapper;

    // 查询文章详情，increaseReadCount 为 true 时阅读数+1（管理端查看不计数）
    public KnowledgeArticleResponseDTO getArticleDetail(String id, boolean increaseReadCount) {
        KnowledgeArticle article = knowledgeArticleMapper.selectById(id);
        if(article == null) {
            return null;
        }

        if(increaseReadCount) {
            UpdateWrapper<KnowledgeArticle> updateWrapper = new UpdateWrapper<>();
            updateWrapper.eq("id", id).setSql("read_count = read_count + 1");
            knowledgeArticleMapper.update(null, updateWrapper);
        }

        KnowledgeArticleResponseDTO dto = new KnowledgeArticleResponseDTO();
        dto.setId(article.getId());
        dto.setCategoryId(article.getCategoryId());
        KnowledgeCategory category = article.getCategoryId() == null ? null
                : knowledgeCategoryMapper.selectById(article.getCategoryId());
        dto.setCategoryName(category == null ? null : category.getCategoryName());
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setContent(article.getContent());
        dto.setCoverImage(article.getCoverImage());
        dto.setTags(article.getTags());
        dto.setTagArray(splitTags(article.getTags()));
        dto.setAuthorId(article.getAuthorId());
        User author = article.getAuthorId() == null ? null : userMapper.selectById(article.getAuthorId());
        if(author != null) {
            dto.setAuthorName(StrUtil.isBlank(author.getNickname()) ? author.getUsername() : author.getNickname());
        }
        dto.setReadCount(article.getReadCount() == null ? (increaseReadCount ? 1 : 0)
                : (increaseReadCount ? article.getReadCount() + 1 : article.getReadCount()));
        dto.setStatus(article.getStatus());
        dto.setPublishedAt(article.getPublishedAt());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setUpdatedAt(article.getUpdatedAt());
        return dto;
    }

    // 删除文章，文章不存在返回 false
    public boolean deleteArticle(String id) {
        KnowledgeArticle article = knowledgeArticleMapper.selectById(id);
        if(article == null) {
            return false;
        }
        knowledgeArticleMapper.deleteById(id);
        return true;
    }

    // 更新文章状态，文章不存在返回 false
    public boolean updateStatus(String id, Integer status) {
        KnowledgeArticle article = knowledgeArticleMapper.selectById(id);
        if(article == null) {
            return false;
        }
        KnowledgeArticle update = new KnowledgeArticle();
        update.setId(id);
        update.setStatus(status);
        knowledgeArticleMapper.updateById(update);
        return true;
    }

    // 新增/保存文章：id 已存在则更新，否则新增
    public String saveArticle(Long authorId, String id, String title, String content, String coverImage,
                              Long categoryId, String summary, String tags) {
        KnowledgeArticle article = StrUtil.isBlank(id) ? null : knowledgeArticleMapper.selectById(id);
        if(article == null) {
            article = new KnowledgeArticle();
            article.setId(StrUtil.isBlank(id) ? IdUtil.fastSimpleUUID() : id);
            article.setAuthorId(authorId);
            article.setStatus(1);
            article.setReadCount(0);
            article.setPublishedAt(LocalDateTime.now());
            fillArticle(article, title, content, coverImage, categoryId, summary, tags);
            knowledgeArticleMapper.insert(article);
        } else {
            fillArticle(article, title, content, coverImage, categoryId, summary, tags);
            knowledgeArticleMapper.updateById(article);
        }
        return article.getId();
    }

    private void fillArticle(KnowledgeArticle article, String title, String content, String coverImage,
                             Long categoryId, String summary, String tags) {
        article.setTitle(title);
        article.setContent(content);
        article.setCoverImage(coverImage);
        article.setCategoryId(categoryId);
        article.setSummary(summary);
        article.setTags(tags);
    }

    // 分页查询知识文章（管理端列表，条件均可选）
    public Page<KnowledgeArticleResponseDTO> pageArticles(KnowledgeArticleQueryDTO query) {
        long currentPage = query.getCurrentPage() == null ? 1 : query.getCurrentPage();
        long size = query.getSize() == null ? 10 : query.getSize();
        Page<KnowledgeArticle> page = new Page<>(currentPage, size);

        QueryWrapper<KnowledgeArticle> queryWrapper = new QueryWrapper<>();
        if(StrUtil.isNotBlank(query.getTitle())) {
            queryWrapper.like("title", query.getTitle().trim());
        }
        if(query.getCategoryId() != null) {
            queryWrapper.eq("category_id", query.getCategoryId());
        }
        if(query.getStatus() != null) {
            queryWrapper.eq("status", query.getStatus());
        }
        if(StrUtil.isNotBlank(query.getAuthorName())) {
            List<Long> authorIds = findAuthorIdsByName(query.getAuthorName().trim());
            if(authorIds.isEmpty()) {
                Page<KnowledgeArticleResponseDTO> emptyPage = new Page<>(currentPage, size, 0);
                emptyPage.setRecords(new ArrayList<>());
                return emptyPage;
            }
            queryWrapper.in("author_id", authorIds);
        }
        queryWrapper.orderBy(true, isAsc(query.getSortDirection()), resolveSortColumn(query.getSortField()));
        knowledgeArticleMapper.selectPage(page, queryWrapper);

        List<KnowledgeArticle> articles = page.getRecords();
        Map<Long, String> categoryNameMap = getCategoryNameMap(articles);
        Map<Long, String> authorNameMap = getAuthorNameMap(articles);

        List<KnowledgeArticleResponseDTO> records = new ArrayList<>();
        for (KnowledgeArticle article : articles) {
            KnowledgeArticleResponseDTO dto = new KnowledgeArticleResponseDTO();
            dto.setId(article.getId());
            dto.setCategoryId(article.getCategoryId());
            dto.setCategoryName(categoryNameMap.get(article.getCategoryId()));
            dto.setTitle(article.getTitle());
            dto.setSummary(article.getSummary());
            dto.setCoverImage(article.getCoverImage());
            dto.setTags(article.getTags());
            dto.setTagArray(splitTags(article.getTags()));
            dto.setAuthorId(article.getAuthorId());
            dto.setAuthorName(authorNameMap.get(article.getAuthorId()));
            dto.setReadCount(article.getReadCount());
            dto.setStatus(article.getStatus());
            dto.setPublishedAt(article.getPublishedAt());
            dto.setCreatedAt(article.getCreatedAt());
            dto.setUpdatedAt(article.getUpdatedAt());
            records.add(dto);
        }

        Page<KnowledgeArticleResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }

    // 把逗号分隔的标签字符串拆成数组（兼容中英文逗号）
    private List<String> splitTags(String tags) {
        List<String> tagArray = new ArrayList<>();
        if(StrUtil.isBlank(tags)) {
            return tagArray;
        }
        for(String tag : tags.split("[,，]")) {
            String value = tag.trim();
            if(StrUtil.isNotBlank(value)) {
                tagArray.add(value);
            }
        }
        return tagArray;
    }

    // 按昵称或用户名模糊查作者ID
    private List<Long> findAuthorIdsByName(String authorName) {
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        queryWrapper.like(User::getNickname, authorName)
                .or()
                .like(User::getUsername, authorName);
        List<Long> authorIds = new ArrayList<>();
        for (User user : userMapper.selectList(queryWrapper)) {
            authorIds.add(user.getId());
        }
        return authorIds;
    }

    // 把排序字段解析成数据库列名，非法值用发布时间兜底
    private String resolveSortColumn(String sortField) {
        if(StrUtil.isBlank(sortField)) {
            return "published_at";
        }
        String column = StrUtil.toUnderlineCase(sortField.trim());
        return ALLOWED_SORT_FIELDS.contains(column) ? column : "published_at";
    }

    // 批量取作者名称（昵称为空时用用户名）
    private Map<Long, String> getAuthorNameMap(List<KnowledgeArticle> articles) {
        List<Long> authorIds = new ArrayList<>();
        for (KnowledgeArticle article : articles) {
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

    // 排序方向，默认倒序
    private boolean isAsc(String sortDirection) {
        return "asc".equalsIgnoreCase(StrUtil.trim(sortDirection));
    }

    // 批量取分类名称
    private Map<Long, String> getCategoryNameMap(List<KnowledgeArticle> articles) {
        List<Long> categoryIds = new ArrayList<>();
        for (KnowledgeArticle article : articles) {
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
}
