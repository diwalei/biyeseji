package org.example.aispingboot.DTO.query;

import lombok.Data;

/**
 * 分页查询参数基类。
 *
 * 为什么一个 DTO 里放了 5 个分页字段？
 * 因为项目里不同页面传参习惯不同：
 *   前台列表：?pageNum=1&pageSize=10
 *   后台列表：?currentPage=1&size=10
 *   部分接口：?current=1&size=10
 * 这里全部接收，再用 resolveCurrent() / resolveSize() 统一成两个值。
 *
 * 约定：字段都是 Integer，前端没传时为 null。
 */
@Data
public class PageQueryDTO {

    // "第几页"的三种写法，哪个有值用哪个
    private Integer currentPage;
    private Integer pageNum;
    private Integer current;

    // "每页几条"的两种写法
    private Integer size;
    private Integer pageSize;

    /**
     * 解析出最终使用的"第几页"。
     * 规则：按 currentPage → pageNum → current 的顺序，取第一个 > 0 的值；
     *      都没有（没传 / 传了 0 或负数）就默认第 1 页。
     */
    public long resolveCurrent() {
        long value = firstPositive(currentPage, pageNum, current);
        return value > 0 ? value : 1;
    }

    /**
     * 解析出最终使用的"每页几条"。
     * 规则：按 size → pageSize 的顺序取第一个 > 0 的值；都没有就默认 10 条。
     */
    public long resolveSize() {
        long value = firstPositive(size, pageSize);
        return value > 0 ? value : 10;
    }

    /**
     * 从一组参数里取第一个"非 null 且 > 0"的值；都没有则返回 0。
     * 例：firstPositive(null, 2, null) → 2
     */
    private long firstPositive(Integer... values) {
        for (Integer value : values) {
            if (value != null && value > 0) {
                return value;
            }
        }
        return 0;
    }
}
