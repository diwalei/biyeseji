package org.example.aispingboot.DTO.command;

import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 管理员修改用户状态（封禁 / 解封）
 */
@Data
public class AdminUserStatusUpdateDTO {

    /** 0 禁用 1 正常 */
    @NotNull(message = "状态不能为空")
    private Integer status;
}
