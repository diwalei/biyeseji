package org.example.aispingboot.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.response.ArticleResponseDTO;
import org.example.aispingboot.entity.UserFavorite;
import org.example.aispingboot.mapper.UserFavoriteMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 前台文章收藏
 */
@Service
public class FavoriteService {

    @Autowired
    private UserFavoriteMapper favoriteMapper;

    @Autowired
    private KnowledgeService knowledgeService;

    /**
     * 收藏文章（重复收藏不报错，直接返回 true）
     */
    public boolean add(Long userId, String articleId) {
        if (knowledgeService.detail(articleId, false) == null) {
            return false;
        }
        if (isFavorited(userId, articleId)) {
            return true;
        }
        UserFavorite favorite = new UserFavorite();
        favorite.setUserId(userId);
        favorite.setArticleId(articleId);
        favorite.setCreatedAt(LocalDateTime.now());
        favoriteMapper.insert(favorite);
        return true;
    }

    /**
     * 取消收藏
     */
    public boolean remove(Long userId, String articleId) {
        return favoriteMapper.delete(new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getArticleId, articleId)) > 0;
    }

    public boolean isFavorited(Long userId, String articleId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId)
                .eq(UserFavorite::getArticleId, articleId)) > 0;
    }

    public long count(Long userId) {
        return favoriteMapper.selectCount(new LambdaQueryWrapper<UserFavorite>()
                .eq(UserFavorite::getUserId, userId));
    }

    /**
     * 我的收藏（按收藏时间倒序）
     *
     * 关键设计：分页的主表是 user_favorite，而不是 knowledge_article。
     * 因为 total 必须是"收藏总数"、每页必须是"第 N 页的收藏记录"，
     * 先分页收藏记录，再按这批 articleId 去补文章内容，翻页和总数才准确。
     */
    public Page<ArticleResponseDTO> pageFavorites(Long userId, long current, long size) {
        // ① 先对收藏表做真分页：只查当前登录用户，按收藏时间倒序
        //    第二个排序字段 id 是为了 createdAt 相同时顺序稳定
        Page<UserFavorite> page = favoriteMapper.selectPage(
                new Page<>(current, size),
                new LambdaQueryWrapper<UserFavorite>()
                        .eq(UserFavorite::getUserId, userId)
                        .orderByDesc(UserFavorite::getCreatedAt)
                        .orderByDesc(UserFavorite::getId));

        // ② 取出当前页所有文章 id（保持收藏时间倒序）
        //    stream().map().collect()：把 List<UserFavorite> 一对一投影成 List<String>
        //    UserFavorite::getArticleId 是方法引用，等价于 f -> f.getArticleId()
        List<String> articleIds = page.getRecords().stream()
                .map(UserFavorite::getArticleId)
                .collect(Collectors.toList());

        // ③ 构建 "文章 id → 收藏时间" 的字典，供下面回填 favoritedAt 用
        //    Collectors.toMap 三个参数：
        //      keyMapper     取 key：文章 id
        //      valueMapper   取 value：收藏时间
        //      mergeFunction (a, b) -> a：key 重复时保留先出现的，避免抛 IllegalStateException
        //    用 Map 反查是 O(1)；若每次遍历列表找，会变成 O(n²)
        Map<String, LocalDateTime> favoriteTimeMap = page.getRecords().stream()
                .collect(Collectors.toMap(UserFavorite::getArticleId, UserFavorite::getCreatedAt, (a, b) -> a));

        // ④ 按 id 批量取文章内容（标题、封面、分类名、作者名等），内部只查一次文章表
        //    返回顺序与传入的 articleIds 一致，保证页面仍是"最近收藏在前"
        List<ArticleResponseDTO> records = knowledgeService.listSimpleByIds(articleIds);

        // ⑤ 把收藏时间塞回每篇文章：文章 DTO 本身没有这个字段，它来自收藏表
        records.forEach(dto -> dto.setFavoritedAt(favoriteTimeMap.get(dto.getId())));

        // ⑥ 重新组装 Page：泛型从 UserFavorite 换成 ArticleResponseDTO，
        //    current / size / total 原样保留，前端分页器据此算总页数
        Page<ArticleResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        result.setRecords(records);
        return result;
    }
}
