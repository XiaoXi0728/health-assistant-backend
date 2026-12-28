package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.response.UserFavoriteResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.UserFavoriteService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/knowledge/favorite")
public class UserFavoriteController {
    @Autowired
    private UserFavoriteService userFavoriteService;

    // 收藏文章
    @PostMapping("/{articleId}")
    public Result<Void> addFavorite(@PathVariable("articleId") String articleId) {
        if(!userFavoriteService.addFavorite(getCurrentUserId(), articleId)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok();
    }

    // 取消收藏
    @DeleteMapping("/{articleId}")
    public Result<Void> removeFavorite(@PathVariable("articleId") String articleId) {
        if(!userFavoriteService.removeFavorite(getCurrentUserId(), articleId)) {
            return Result.error(ResultCode.BUSINESS_ERROR.getCode(), "尚未收藏该文章", null);
        }
        return Result.ok();
    }

    // 当前用户是否已收藏该文章
    @GetMapping("/status/{articleId}")
    public Result<Boolean> favoriteStatus(@PathVariable("articleId") String articleId) {
        return Result.ok(userFavoriteService.isFavorited(getCurrentUserId(), articleId));
    }

    // 我的收藏分页列表
    @GetMapping("/page")
    public Result<Page<UserFavoriteResponseDTO>> pageFavorites(
            @RequestParam(value = "currentPage", required = false) Long currentPage,
            @RequestParam(value = "size", required = false) Long size) {
        return Result.ok(userFavoriteService.pageFavorites(getCurrentUserId(), currentPage, size));
    }

    // 从当前请求的token中解析用户ID
    private Long getCurrentUserId() {
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        return jwt.getClaim("userId").asLong();
    }
}
