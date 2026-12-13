package org.example.aispingboot.service;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.example.aispingboot.DTO.command.ArticleCreateDTO;
import org.example.aispingboot.DTO.response.ArticleResponseDTO;
import org.example.aispingboot.DTO.response.CategoryResponseDTO;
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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 知识库模块的业务层：分类查询 + 文章增删改查。
 *
 * 职责边界：
 * - 只处理业务规则和数据库读写，不接触 HttpServletRequest / token；
 * - 需要"当前用户"时由 Controller 解析好 userId 再传进来（create 的 authorId）；
 * - 返回值统一用 DTO，不把数据库实体直接暴露给前端（实体里有 createdBy 等内部字段）。
 *
 * 依赖三个 Mapper：
 * - articleMapper  ：文章表
 * - categoryMapper ：分类表
 * - userMapper     ：用户表，只用来把 authorId 翻译成作者昵称
 */
@Service
public class KnowledgeService {

    /** 文章表访问入口 */
    @Autowired
    private KnowledgeArticleMapper articleMapper;

    /** 分类表访问入口 */
    @Autowired
    private KnowledgeCategoryMapper categoryMapper;

    /** 用户表访问入口：文章列表要把 authorId 转成"作者昵称"显示 */
    @Autowired
    private UserMapper userMapper;

    /**
     * 分类列表（前端只需要平铺数组，按 sortOrder 排序）
     */
    public List<CategoryResponseDTO> categoryList() {
        // 一次查出全部分类；排序规则：先按人工配置的 sortOrder 升序，再按 id 升序
        // 第二个排序字段是为了"sortOrder 相同时也有稳定顺序"，避免每次刷新顺序乱跳
        List<KnowledgeCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<KnowledgeCategory>()
                        .orderByAsc(KnowledgeCategory::getSortOrder)
                        .orderByAsc(KnowledgeCategory::getId));

        // 实体列表 → DTO 列表：字段逐个搬运，并额外计算 statusText、articleCount
        return categories.stream().map(category -> {
            CategoryResponseDTO dto = new CategoryResponseDTO();
            dto.setId(category.getId());
            dto.setParentId(category.getParentId());
            dto.setCategoryName(category.getCategoryName());
            dto.setCategoryCode(category.getCategoryCode());
            dto.setDescription(category.getDescription());
            dto.setSortOrder(category.getSortOrder());
            dto.setStatus(category.getStatus());
            // 状态码转文案：1 → 启用，其余（含 null）→ 禁用，前端直接展示不用再判断
            dto.setStatusText(category.getStatus() != null && category.getStatus() == 1 ? "启用" : "禁用");
            dto.setCreatedAt(category.getCreatedAt());
            dto.setUpdatedAt(category.getUpdatedAt());
            // 统计该分类下的文章数：给每个分类单独发一条 COUNT
            // 注意这里有 N+1：而分类通常只有十几个，所以影响可控；分类多了应改成 GROUP BY 一次统计
            dto.setArticleCount(articleMapper.selectCount(new LambdaQueryWrapper<KnowledgeArticle>()
                    .eq(KnowledgeArticle::getCategoryId, category.getId())));
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * 文章分页查询（前台知识库列表、后台文章管理共用）。
     *
     * 整体流程分三步：
     * ① 拼查询条件（筛选 + 排序） ② 让分页插件执行真分页 ③ 把实体转成 DTO 并补上分类名、作者名
     *
     * @param current       第几页（从 1 开始，由 Controller 统一兜底默认值）
     * @param size          每页几条
     * @param title         标题模糊搜索，可为空
     * @param categoryId    分类筛选，可为空
     * @param status        状态筛选：0 草稿 / 1 已发布 / 2 已下线，可为空
     * @param sortField     排序字段：publishedAt / readCount / updatedAt，可为空
     * @param sortDirection 排序方向：asc / desc，默认 desc
     * @return 分页结果，records 中是不带正文的列表项
     */
    public Page<ArticleResponseDTO> pageArticles(long current, long size, String title,
                                                 Long categoryId, Integer status,
                                                 String sortField, String sortDirection) {
        // ===== ① 拼查询条件：只有参数有值时才追加该条件，避免生成 "WHERE title IS NULL" 这类错误 SQL =====
        LambdaQueryWrapper<KnowledgeArticle> wrapper = new LambdaQueryWrapper<>();
        if (StrUtil.isNotBlank(title)) {
            // 标题模糊匹配：SQL 为 title LIKE '%关键字%'
            wrapper.like(KnowledgeArticle::getTitle, title);
        }
        if (categoryId != null) {
            // 分类精确匹配：category_id = ?
            wrapper.eq(KnowledgeArticle::getCategoryId, categoryId);
        }
        if (status != null) {
            // 状态精确匹配：status = ?（后台传 0/1/2，前台不传则该条件不生效）
            wrapper.eq(KnowledgeArticle::getStatus, status);
        }

        // ===== ② 排序：先看前端要按哪个字段排，再看升序还是降序 =====
        // "asc".equalsIgnoreCase(x) 把 null 安全地当作 false，不用先判空
        boolean asc = "asc".equalsIgnoreCase(sortDirection);
        if ("publishedAt".equalsIgnoreCase(sortField)) {
            // orderBy(是否生效, 是否升序, 字段)：第一个参数 true 表示该排序条件始终生效
            wrapper.orderBy(true, asc, KnowledgeArticle::getPublishedAt);
        } else if ("readCount".equalsIgnoreCase(sortField)) {
            // 前台"推荐阅读"用这个：按阅读量排序
            wrapper.orderBy(true, asc, KnowledgeArticle::getReadCount);
        } else if ("updatedAt".equalsIgnoreCase(sortField)) {
            wrapper.orderBy(true, asc, KnowledgeArticle::getUpdatedAt);
        } else {
            // 默认按更新时间倒序，前台列表看起来最"新"
            wrapper.orderByDesc(KnowledgeArticle::getUpdatedAt);
        }

        // ===== ③ 真分页查询 =====
        // 两个入参：Page(页码, 每页条数) 和 条件包装器。
        // MyBatis-Plus 的分页插件会拦截这条 SQL，自动改成两步执行：
        //   1) SELECT COUNT(*) ... 得到总条数，写入 page.total
        //   2) SELECT ... LIMIT (current-1)*size, size 只取当前页数据
        // 所以数据库里有一万条也只返回 size 条，不会全量加载到内存。
        Page<KnowledgeArticle> page = articleMapper.selectPage(new Page<>(current, size), wrapper);

        // ===== ④ 批量补"分类名"和"作者名"，避免 N+1 查询 =====
        // categoryNames()：一次性查出全部分类，构建 id → 分类名 的字典（分类数量少，全量查可接受）
        // authorNames(records)：对本页出现的作者 id 去重后，用一条 IN 查询批量取用户名
        // 如果放在循环里逐条查，20 条数据就会多出 20 次 SQL
        Map<Long, String> categoryNames = categoryNames();
        Map<Long, String> authorNames = authorNames(page.getRecords());

        // ===== ⑤ 实体列表 → DTO 列表 =====
        // stream().map().collect()：逐条转换，把数据库实体转成前端要的出参对象
        // 最后那个 false 表示"不返回正文 content"——列表页不需要几万字的正文，
        // 既省带宽也省序列化时间，只有详情接口才传 true
        List<ArticleResponseDTO> records = page.getRecords().stream()
                .map(article -> toDTO(article, categoryNames.get(article.getCategoryId()),
                        authorNames.get(article.getAuthorId()), false))
                .collect(Collectors.toList());

        // ===== ⑥ 重新组装一个 Page 返回 =====
        // 不能直接改原 Page 的泛型，所以新建一个 Page<ArticleResponseDTO>，
        // 把 current / size / total 原样抄过来，保证前端分页器还能算出总页数
        Page<ArticleResponseDTO> result = new Page<>(page.getCurrent(), page.getSize(), page.getTotal());
        // 把转换好的 DTO 列表塞进去（注意：原 Page 的 records 是实体，这里被替换成 DTO）
        result.setRecords(records);
        return result;
    }

    /**
     * 按 ID 批量取文章（我的收藏列表用），不返回正文，保持传入的 id 顺序
     */
    public List<ArticleResponseDTO> listSimpleByIds(List<String> ids) {
        // 收藏列表为空时直接返回空列表，避免后面拼出 "IN ()" 这种非法 SQL
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        // 一条 IN 查询把所有文章捞出来（不是逐条查，避免 N+1）
        List<KnowledgeArticle> articles = articleMapper.selectBatchIds(ids);
        // 转成 id → 文章 的字典，方便下面按收藏顺序取
        // 第三个参数 (a, b) -> a 是"重复 key 时保留第一个"，防止 toMap 遇到重复抛 IllegalStateException
        Map<String, KnowledgeArticle> articleMap = articles.stream()
                .collect(Collectors.toMap(KnowledgeArticle::getId, Function.identity(), (a, b) -> a));

        // 批量补分类名、作者名，同样各只查一次
        Map<Long, String> categoryNames = categoryNames();
        Map<Long, String> authorNames = authorNames(articles);

        // 注意：这里不能用 stream 直接遍历 articles，因为 selectBatchIds 不保证顺序
        // 必须按调用方传入的 ids 顺序遍历，收藏列表才能保持"最近收藏在前"的展示顺序
        List<ArticleResponseDTO> result = new ArrayList<>();
        for (String id : ids) {
            KnowledgeArticle article = articleMap.get(id);
            // 文章可能已被删除，收藏记录还在：跳过而不是报错
            if (article == null) {
                continue;
            }
            // 最后一个参数 false：收藏列表也不需要正文
            result.add(toDTO(article, categoryNames.get(article.getCategoryId()),
                    authorNames.get(article.getAuthorId()), false));
        }
        return result;
    }

    /**
     * 文章详情，默认给阅读量 +1
     */
    public ArticleResponseDTO detail(String id, boolean increaseReadCount) {
        // 先查文章，查不到返回 null，由 Controller 决定转成什么提示
        KnowledgeArticle article = articleMapper.selectById(id);
        if (article == null) {
            return null;
        }
        if (increaseReadCount) {
            ArticleResponseDTO dto = new ArticleResponseDTO();
            // 只构造一个"只带 id 和 readCount"的对象，交给 updateById
            // MyBatis-Plus 的 updateById 默认只更新非 null 字段，
            // 所以这条 UPDATE 只会改 read_count，不会把标题正文覆盖成 null
            KnowledgeArticle update = new KnowledgeArticle();
            update.setId(id);
            // readCount 可能为 null（历史数据），先兜底成 0 再 +1
            update.setReadCount((article.getReadCount() == null ? 0 : article.getReadCount()) + 1);
            articleMapper.updateById(update);
            // 把内存里的实体也同步成新值，保证下面返回给前端的阅读数是最新的（不用再查一次库）
            article.setReadCount(update.getReadCount());
            // withContent = true：详情页需要正文
            return toDTO(article, null, null, true);
        }
        // 不增加阅读量（后台预览等场景）：直接返回详情
        return toDTO(article, null, null, true);
    }

    /**
     * 新增文章
     */
    public ArticleResponseDTO create(ArticleCreateDTO commandDTO, Long authorId) {
        // 实体逐字段赋值（不用 BeanUtil.copy 是为了显式控制哪些字段允许前端传）
        KnowledgeArticle article = new KnowledgeArticle();
        // id 优先用前端传的：前端上传封面时已经生成了 businessId，让文章 id 与封面归属一致；
        // 没传就由后端生成 32 位无横线 UUID
        article.setId(StrUtil.isNotBlank(commandDTO.getId()) ? commandDTO.getId() : IdUtil.simpleUUID());
        article.setCategoryId(commandDTO.getCategoryId());
        article.setTitle(commandDTO.getTitle());
        article.setSummary(commandDTO.getSummary());
        article.setContent(commandDTO.getContent());
        article.setCoverImage(commandDTO.getCoverImage());
        // 标签在库里是一个逗号分隔的字符串，如 "焦虑,压力"
        article.setTags(commandDTO.getTags());
        // 作者来自 token（Controller 解析后传入），不接受前端伪造
        article.setAuthorId(authorId);
        article.setReadCount(0);
        // 状态：前端没传就默认 0（草稿），避免出现 null 状态导致前端判断异常
        int status = commandDTO.getStatus() == null ? 0 : commandDTO.getStatus();
        article.setStatus(status);
        // 只有"直接发布"才写发布时间；草稿的 published_at 保持 null，
        // 后续从草稿改成发布时再补（见 update 方法）
        if (status == 1) {
            article.setPublishedAt(LocalDateTime.now());
        }
        article.setCreatedAt(LocalDateTime.now());
        article.setUpdatedAt(LocalDateTime.now());

        // 插入数据库（这里没有判重：标题允许重复）
        articleMapper.insert(article);
        // 直接把刚插入的实体转成 DTO 返回，前端拿到 id 和完整字段
        return toDTO(article, null, null, true);
    }

    /**
     * 编辑文章
     */
    public boolean update(String id, ArticleCreateDTO commandDTO) {
        // 先确认文章存在，不存在直接返回 false（Controller 据此提示"文章不存在"）
        KnowledgeArticle exist = articleMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        // 同样构造一个"只带要改字段"的对象；updateById 只更新非 null 字段，
        // 所以没赋值的字段（如 readCount、authorId、publishedAt）不会被清空
        KnowledgeArticle update = new KnowledgeArticle();
        update.setId(id);
        update.setCategoryId(commandDTO.getCategoryId());
        update.setTitle(commandDTO.getTitle());
        update.setSummary(commandDTO.getSummary());
        update.setContent(commandDTO.getContent());
        update.setCoverImage(commandDTO.getCoverImage());
        update.setTags(commandDTO.getTags());
        // 状态允许前端不传（部分更新）：不传就保持数据库里的原状态
        if (commandDTO.getStatus() != null) {
            update.setStatus(commandDTO.getStatus());
            // 关键规则：从"草稿/下线"改成"已发布"，且历史上从未发布过，才补发布时间。
            // 已经发布过的文章再次编辑或重新上线，不覆盖原来的首次发布时间
            if (commandDTO.getStatus() == 1 && exist.getPublishedAt() == null) {
                update.setPublishedAt(LocalDateTime.now());
            }
        }
        update.setUpdatedAt(LocalDateTime.now());
        // 返回受影响行数是否大于 0，表示更新是否真正生效
        return articleMapper.updateById(update) > 0;
    }

    /**
     * 发布 / 下线
     */
    public boolean changeStatus(String id, Integer status) {
        // 文章不存在则失败，避免 updateById 影响 0 行被误判成成功
        KnowledgeArticle exist = articleMapper.selectById(id);
        if (exist == null) {
            return false;
        }
        // 只构造 id + 要改的字段，其他字段（标题、正文等）不会被动到
        KnowledgeArticle update = new KnowledgeArticle();
        update.setId(id);
        update.setStatus(status);
        update.setUpdatedAt(LocalDateTime.now());
        // 从草稿/下线改成发布时，如果从未发布过，补上首次发布时间
        if (status != null && status == 1 && exist.getPublishedAt() == null) {
            update.setPublishedAt(LocalDateTime.now());
        }
        return articleMapper.updateById(update) > 0;
    }

    /**
     * 删除文章（物理删除）
     */
    public boolean delete(String id) {
        // 注意：这里没有级联清理 user_favorite 里的收藏记录，
        // 删文章后会留下"收藏了但文章不存在"的脏数据（收藏列表查询时会跳过，不会报错）
        return articleMapper.deleteById(id) > 0;
    }

    // ============ 内部方法 ============

    /**
     * 构建 "分类 id → 分类名" 的字典。
     * 分类表数据量很小，直接全表查出后在内存里做映射，供列表页批量补名字。
     */
    private Map<Long, String> categoryNames() {
        return categoryMapper.selectList(null).stream()
                // toMap 的第三个参数 (a, b) -> a：遇到重复 key 时保留先出现的，避免抛 IllegalStateException
                .collect(Collectors.toMap(KnowledgeCategory::getId, KnowledgeCategory::getCategoryName, (a, b) -> a));
    }

    /**
     * 构建 "作者 id → 作者显示名" 的字典。
     * 先对本页文章的作者 id 去重，再用一条 IN 查询批量取用户，避免每条文章查一次用户表（N+1）。
     */
    private Map<Long, String> authorNames(List<KnowledgeArticle> articles) {
        List<Long> authorIds = articles.stream()
                .map(KnowledgeArticle::getAuthorId)
                // 过滤 null：历史数据可能没有作者
                .filter(java.util.Objects::nonNull)
                // 去重：20 篇文章可能只有 2 个作者，没必要查 20 次
                .distinct()
                .collect(Collectors.toList());
        // 没有作者 id 时直接返回空字典，避免拼出 "IN ()" 非法 SQL
        if (authorIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(authorIds).stream()
                // getDisplayName()：有昵称用昵称，否则用用户名（实体里已有这个方法）
                .collect(Collectors.toMap(User::getId, User::getDisplayName, (a, b) -> a));
    }

    /**
     * 实体 → 出参 DTO 的统一转换。
     *
     * @param categoryName 已批量查好的分类名；传 null 表示调用方没查，本方法会补查一次
     * @param authorName   已批量查好的作者名；传 null 同理
     * @param withContent  是否返回正文：列表/收藏传 false（省带宽），详情传 true
     */
    private ArticleResponseDTO toDTO(KnowledgeArticle article, String categoryName, String authorName, boolean withContent) {
        ArticleResponseDTO dto = new ArticleResponseDTO();
        dto.setId(article.getId());
        dto.setCategoryId(article.getCategoryId());
        dto.setTitle(article.getTitle());
        dto.setSummary(article.getSummary());
        dto.setCoverImage(article.getCoverImage());
        dto.setTags(article.getTags());
        dto.setAuthorId(article.getAuthorId());
        // 阅读数兜底：数据库里可能是 null，前端按数字渲染，给 0 更安全
        dto.setReadCount(article.getReadCount() == null ? 0 : article.getReadCount());
        dto.setStatus(article.getStatus());
        // 状态码 → 文案，前端直接展示 statusText 即可。
        // switch 先把 null 转成 -1，避免对 null 拆箱抛 NullPointerException
        dto.setStatusText(switch (article.getStatus() == null ? -1 : article.getStatus()) {
            case 0 -> "草稿";
            case 1 -> "已发布";
            case 2 -> "已下线";
            default -> "未知";
        });
        dto.setPublishedAt(article.getPublishedAt());
        dto.setCreatedAt(article.getCreatedAt());
        dto.setUpdatedAt(article.getUpdatedAt());
        // 正文按需返回：列表页数据量大，不需要正文
        if (withContent) {
            dto.setContent(article.getContent());
        }

        // 补分类名、作者名（列表页已批量查好，单个查询时再补一次）
        if (categoryName == null && article.getCategoryId() != null) {
            KnowledgeCategory category = categoryMapper.selectById(article.getCategoryId());
            categoryName = category == null ? null : category.getCategoryName();
        }
        dto.setCategoryName(categoryName);

        if (authorName == null && article.getAuthorId() != null) {
            User author = userMapper.selectById(article.getAuthorId());
            authorName = author == null ? null : author.getDisplayName();
        }
        dto.setAuthorName(authorName);

        // 数据库存的是 "焦虑,压力" 这种逗号分隔字符串，
        // 出参额外提供 tagArray 数组，前端可以直接遍历渲染标签块。
        // split 后逐项 trim 并过滤空串，避免用户输入 "焦虑, ,压力" 时出现空白标签
        if (StrUtil.isNotBlank(article.getTags())) {
            dto.setTagArray(Arrays.stream(article.getTags().split(","))
                    .map(String::trim)
                    .filter(StrUtil::isNotBlank)
                    .collect(Collectors.toList()));
        }
        return dto;
    }
}
