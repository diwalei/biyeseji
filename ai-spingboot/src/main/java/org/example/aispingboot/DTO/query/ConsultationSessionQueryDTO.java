package org.example.aispingboot.DTO.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 咨询会话列表的查询参数。
 *
 * 继承 PageQueryDTO 后，自动拥有分页字段：
 *   currentPage / pageNum / current  → 第几页
 *   size / pageSize                  → 每页几条
 * 以及 resolveCurrent() / resolveSize() 两个解析方法。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class ConsultationSessionQueryDTO extends PageQueryDTO {

    // 后台按用户筛选：传了就看这个用户的会话，不传（null）就看全部。
    // 前台普通用户即使传了这个值也会被后端覆盖成自己的 id（防越权）。
    private Long userId;
}
