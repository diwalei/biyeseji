package org.example.aispingboot.controller;

import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.annotation.Resource;
import jakarta.validation.Valid;
import org.example.aispingboot.DTO.command.AdminUserCreateDTO;
import org.example.aispingboot.DTO.command.AdminUserStatusUpdateDTO;
import org.example.aispingboot.DTO.query.AdminUserQueryDTO;
import org.example.aispingboot.DTO.response.UserLoginResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.enumClass.UserType;
import org.example.aispingboot.service.AdminUserService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 后台用户管理（仅管理员可用）
 */
@RestController
@RequestMapping("/api/admin/users")
public class AdminUserController {

    @Resource
    private AdminUserService adminUserService;

    /**
     * 分页查询用户
     */
    @GetMapping
    public Result<Page<UserLoginResponseDTO.UserDetailResponseDTO>> page(@ModelAttribute AdminUserQueryDTO query) {
        DecodedJWT jwt = requireAdmin();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(adminUserService.page(query));
    }

    /**
     * 管理员创建用户（普通用户 / 管理员）
     */
    @PostMapping
    public Result<UserLoginResponseDTO.UserDetailResponseDTO> create(@Valid @RequestBody AdminUserCreateDTO createDTO) {
        DecodedJWT jwt = requireAdmin();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        return Result.ok(adminUserService.create(createDTO));
    }

    /**
     * 修改用户状态（封禁 / 解封）
     */
    @PutMapping("/{userId}/status")
    public Result<Void> updateStatus(@PathVariable Long userId,
                                     @Valid @RequestBody AdminUserStatusUpdateDTO statusDTO) {
        DecodedJWT jwt = requireAdmin();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        Long operatorId = jwt.getClaim("userId").asLong();
        adminUserService.updateStatus(userId, statusDTO, operatorId);
        return Result.ok();
    }

    /**
     * 删除用户（级联清理关联数据）
     */
    @DeleteMapping("/{userId}")
    public Result<Void> delete(@PathVariable Long userId) {
        DecodedJWT jwt = requireAdmin();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        Long operatorId = jwt.getClaim("userId").asLong();
        adminUserService.delete(userId, operatorId);
        return Result.ok();
    }

    /**
     * 校验当前 token 是否为管理员，不是则返回 null
     */
    private DecodedJWT requireAdmin() {
        try {
            String token = JwtTokenUtil.getCurrentToken();
            DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
            Integer roleType = jwt.getClaim("roleType").asInt();
            if (roleType != null && UserType.ADMIN.getCode().equals(roleType)) {
                return jwt;
            }
            return null;
        } catch (Exception e) {
            return null;
        }
    }
}
