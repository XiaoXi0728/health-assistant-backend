package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.KnowledgeArticleQueryDTO;
import org.example.aispingboot.DTO.command.KnowledgeArticleSaveDTO;
import org.example.aispingboot.DTO.response.KnowledgeArticleResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.KnowledgeArticleService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/knowledge/article")
public class KnowledgeArticleController {
    @Autowired
    private KnowledgeArticleService knowledgeArticleService;

    // 分页查询知识文章列表（标题/分类/状态/作者均可选过滤）
    @GetMapping("/page")
    public Result<Page<KnowledgeArticleResponseDTO>> pageArticles(KnowledgeArticleQueryDTO query) {
        Page<KnowledgeArticleResponseDTO> page = knowledgeArticleService.pageArticles(query);
        return Result.ok(page);
    }

    // 新增文章（支持 JSON 请求体，兼容 form-data）
    @PostMapping
    public Result<String> saveArticle(
            @RequestBody(required = false) KnowledgeArticleSaveDTO body,
            @RequestParam(value = "id", required = false) String id,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "coverImage", required = false) String coverImage,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "summary", required = false) String summary,
            @RequestParam(value = "tags", required = false) String tags) {
        Long authorId = getCurrentUserId();
        boolean isJson = body != null;
        String articleId = knowledgeArticleService.saveArticle(authorId,
                isJson ? body.getId() : id,
                isJson ? body.getTitle() : title,
                isJson ? body.getContent() : content,
                isJson ? body.getCoverImage() : coverImage,
                isJson ? body.getCategoryId() : categoryId,
                isJson ? body.getSummary() : summary,
                isJson ? body.getTags() : tags);
        return Result.ok(articleId);
    }

    // 更新文章状态（支持 JSON 请求体 {"status":1}，兼容 form-data/query 参数）
    @PutMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable("id") String id,
                                     @RequestBody(required = false) Map<String, Object> body,
                                     @RequestParam(value = "status", required = false) Integer status) {
        Integer targetStatus = status;
        if(body != null && body.get("status") != null) {
            targetStatus = Integer.valueOf(body.get("status").toString());
        }
        if(targetStatus == null) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "状态不能为空", null);
        }
        if(!knowledgeArticleService.updateStatus(id, targetStatus)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok();
    }

    // 更新文章（支持 JSON 请求体，兼容 form-data；路径上的 id 为准）
    @PutMapping("/{id}")
    public Result<String> updateArticle(
            @PathVariable("id") String id,
            @RequestBody(required = false) KnowledgeArticleSaveDTO body,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "content", required = false) String content,
            @RequestParam(value = "coverImage", required = false) String coverImage,
            @RequestParam(value = "categoryId", required = false) Long categoryId,
            @RequestParam(value = "summary", required = false) String summary,
            @RequestParam(value = "tags", required = false) String tags) {
        Long authorId = getCurrentUserId();
        boolean isJson = body != null;
        String articleId = knowledgeArticleService.saveArticle(authorId, id,
                isJson ? body.getTitle() : title,
                isJson ? body.getContent() : content,
                isJson ? body.getCoverImage() : coverImage,
                isJson ? body.getCategoryId() : categoryId,
                isJson ? body.getSummary() : summary,
                isJson ? body.getTags() : tags);
        return Result.ok(articleId);
    }

    // 删除文章
    @DeleteMapping("/{id}")
    public Result<Void> deleteArticle(@PathVariable("id") String id) {
        if(!knowledgeArticleService.deleteArticle(id)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok();
    }

    // 查询文章详情
    @GetMapping("/{id}")
    public Result<KnowledgeArticleResponseDTO> getArticle(@PathVariable("id") String id) {
        // 管理端(roleType=2)查看详情不计入阅读数
        boolean increaseReadCount = !Integer.valueOf(2).equals(getCurrentRoleType());
        KnowledgeArticleResponseDTO article = knowledgeArticleService.getArticleDetail(id, increaseReadCount);
        if(article == null) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok(article);
    }

    // 从当前请求的token中解析用户ID
    private Long getCurrentUserId() {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        return jwt.getClaim("userId").asLong();
    }

    // 从当前请求的token中解析角色类型
    private Integer getCurrentRoleType() {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        return jwt.getClaim("roleType").asInt();
    }
}
