package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 文章状态更新参数：0草稿 1已发布 2已下线
 */
@Data
public class ArticleStatusUpdateDTO {

    @NotNull(message = "状态不能为空")
    @Min(value = 0, message = "状态取值为0-2")
    @Max(value = 2, message = "状态取值为0-2")
    private Integer status;
}
