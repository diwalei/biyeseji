package org.example.aispingboot.DTO.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 知识文章列表查询参数
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ArticleListQueryDTO extends PageQueryDTO {

    // 标题模糊查询
    private String title;

    // 分类筛选
    private Long categoryId;

    // 状态筛选 0草稿 1已发布 2已下线
    private Integer status;

    // 排序字段：publishedAt / updatedAt / readCount
    private String sortField;

    // 排序方向：asc / desc
    private String sortDirection;
}
