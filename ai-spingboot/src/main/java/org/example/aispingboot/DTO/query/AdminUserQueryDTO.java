package org.example.aispingboot.DTO.query;

import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 后台用户管理分页查询
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class AdminUserQueryDTO extends PageQueryDTO {

    /** 用户名（模糊） */
    private String username;

    /** 邮箱（模糊） */
    private String email;

    /** 手机号（模糊） */
    private String phone;

    /** 用户类型：1 普通用户 2 管理员，null 表示全部 */
    private Integer userType;

    /** 状态：0 禁用 1 正常，null 表示全部 */
    private Integer status;
}
