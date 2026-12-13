package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.example.aispingboot.DTO.command.ArticleCreateDTO;
import org.example.aispingboot.DTO.command.ArticleStatusUpdateDTO;
import org.example.aispingboot.DTO.query.ArticleListQueryDTO;
import org.example.aispingboot.DTO.response.ArticleResponseDTO;
import org.example.aispingboot.DTO.response.CategoryResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.KnowledgeService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {

    @Autowired
    private KnowledgeService knowledgeService;

    /**
     * 分类列表（前端叫 tree，实际返回平铺数组，前端自己映射）
     */
    @GetMapping("/category/tree")
    public Result<List<CategoryResponseDTO>> categoryTree() {
        return Result.ok(knowledgeService.categoryList());
    }

    /**
     * 文章分页：前台传 currentPage/size + sortField/sortDirection，后台再带 title/categoryId/status
     */
    @GetMapping("/article/page")
    public Result<Page<ArticleResponseDTO>> articlePage(@ModelAttribute ArticleListQueryDTO query) {
        return Result.ok(knowledgeService.pageArticles(
                query.resolveCurrent(),
                query.resolveSize(),
                query.getTitle(),
                query.getCategoryId(),
                query.getStatus(),
                query.getSortField(),
                query.getSortDirection()));
    }

    /**
     * 文章详情，阅读量 +1
     */
    @GetMapping("/article/{id}")
    public Result<ArticleResponseDTO> articleDetail(@PathVariable String id) {
        ArticleResponseDTO dto = knowledgeService.detail(id, true);
        if (dto == null) {
            return Result.error(ResultCode.ERROR.getCode(), "文章不存在", null);
        }
        return Result.ok(dto);
    }

    /**
     * 新增文章
     */
    @PostMapping("/article")
    public Result<ArticleResponseDTO> createArticle(@Valid @RequestBody ArticleCreateDTO createDTO) {
        Long authorId = currentUserId();
        return Result.ok(knowledgeService.create(createDTO, authorId));
    }

    /**
     * 编辑文章
     */
    @PutMapping("/article/{id}")
    public Result<Void> updateArticle(@PathVariable String id, @Valid @RequestBody ArticleCreateDTO createDTO) {
        if (knowledgeService.update(id, createDTO)) {
            return Result.ok();
        }
        return Result.error(ResultCode.ERROR.getCode(), "文章不存在", null);
    }

    /**
     * 发布 / 下线
     */
    @PutMapping("/article/{id}/status")
    public Result<Void> changeStatus(@PathVariable String id, @Valid @RequestBody ArticleStatusUpdateDTO updateDTO) {
        if (knowledgeService.changeStatus(id, updateDTO.getStatus())) {
            return Result.ok();
        }
        return Result.error(ResultCode.ERROR.getCode(), "文章不存在", null);
    }

    /**
     * 删除文章
     */
    @DeleteMapping("/article/{id}")
    public Result<Void> deleteArticle(@PathVariable String id) {
        if (knowledgeService.delete(id)) {
            return Result.ok();
        }
        return Result.error(ResultCode.ERROR.getCode(), "文章不存在", null);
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
