package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * 新增/编辑知识文章的请求参数
 */
@Data
public class ArticleCreateDTO {

    // 编辑时不需要传，新增时前端会提前生成 UUID
    private String id;

    @NotNull(message = "分类不能为空")
    private Long categoryId;

    @NotBlank(message = "标题不能为空")
    @Size(max = 200, message = "标题最多200个字符")
    private String title;

    private String summary;

    @NotBlank(message = "正文内容不能为空")
    private String content;

    private String coverImage;

    // 逗号分隔的标签
    private String tags;

    // 0草稿 1已发布 2已下线
    private Integer status;
}
