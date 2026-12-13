package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.query.PageQueryDTO;
import org.example.aispingboot.DTO.response.ArticleResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.FavoriteService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/favorite")
public class FavoriteController {

    @Autowired
    private FavoriteService favoriteService;

    /**
     * 收藏文章
     */
    @PostMapping("/{articleId}")
    public Result<Boolean> add(@PathVariable String articleId) {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        if (!favoriteService.add(userId, articleId)) {
            return Result.error(ResultCode.ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok(true);
    }

    /**
     * 取消收藏
     */
    @DeleteMapping("/{articleId}")
    public Result<Boolean> remove(@PathVariable String articleId) {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(favoriteService.remove(userId, articleId));
    }

    /**
     * 判断当前用户是否收藏了这篇文章
     */
    @GetMapping("/check/{articleId}")
    public Result<Boolean> check(@PathVariable String articleId) {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(favoriteService.isFavorited(userId, articleId));
    }

    /**
     * 我的收藏列表
     */
    @GetMapping("/page")
    public Result<Page<ArticleResponseDTO>> page(@ModelAttribute PageQueryDTO query) {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(favoriteService.pageFavorites(userId, query.resolveCurrent(), query.resolveSize()));
    }

    /**
     * 我的收藏数量
     */
    @GetMapping("/count")
    public Result<Long> count() {
        Long userId = currentUserId();
        if (userId == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(favoriteService.count(userId));
    }

    private Long currentUserId() {
        try {
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
            return jwt.getClaim("userId").asLong();
        } catch (Exception e) {
            return null;
        }
    }
}
