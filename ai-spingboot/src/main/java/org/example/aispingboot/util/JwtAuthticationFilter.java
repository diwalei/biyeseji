package org.example.aispingboot.util;

import cn.hutool.json.JSONUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.aispingboot.DTO.response.UserLoginResponseDTO;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.config.SecurityConfig;
import org.example.aispingboot.enumClass.UserStatus;
import org.example.aispingboot.service.UserService;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;
import java.util.List;
//继承onceper,这是 Spring 提供的过滤器基类，保证同一个请求只执行一次`doFilterInternal` 。即使请求经过内部转发（forward）或异步处理再次进入链，也不会重复执行。
public class JwtAuthticationFilter extends OncePerRequestFilter {
    @Resource
    private UserService userService;
    @Override
//    不需要过滤的方法
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // 公开路径 + 前台知识库的 GET 请求跳过 token 解析
        return SecurityConfig.isPublicRequest(request);
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {
        // 获取请求的URI和方法
        String requestUri = request.getRequestURI();
        String method = request.getMethod();
        System.out.println(requestUri);
        System.out.println(method);
        // 1. 提取 JWT token 使用jwt工具
        String token = JwtTokenUtil.extractTokenFromRequest(request);
        if (StringUtils.hasText(token)) {
            // 2. 验证token并获取用户信息 ，解析出的数据validationResult
            JwtTokenUtil.TokenVerificationResult validationResult = JwtTokenUtil.validateToken(token);
            if (validationResult != null && validationResult.isValid()) {
                // 3. 查询用户信息验证用户的状态,封禁状态必须实时生效 ——管理员刚封了人，不能让人靠旧 token
                UserLoginResponseDTO.UserDetailResponseDTO user = userService.getUserById(validationResult.getUserId());
                System.out.println(JSONUtil.parseObj(user));

                if (user != null && UserStatus.NORMAL.getCode().equals(user.getStatus())) {
                    // 4. 创建Spring Security认证对象
                    List<SimpleGrantedAuthority> authorities = Collections.singletonList(
                            //一条权限,2 就是 userType（管理员）
                            new SimpleGrantedAuthority("ROLE_" + validationResult.getRoleType())
                    );


//                    //通行证，用 三个参数 的构造器创建`UsernamePasswordAuthenticationToken` ，表示“这个用户已经认证过了”；如果使用两个参数的构造器，则表示“待认证”
                     UsernamePasswordAuthenticationToken authcation = new UsernamePasswordAuthenticationToken(
                            validationResult.getUsername(), // 用户名作为主体
                            null,
                            authorities  //权限列表
                    );

                     // 设置认证信息到Spring Securtity上下文，登记通行证
                    SecurityContextHolder.getContext().setAuthentication(authcation);

                    // 将token存储到请求属性中避免重复解析 过滤器已经处理过 token（验签、查过期、查用户），结果直接留着给后面用。Controller 里`getCurrentToken()` 就不用再`getHeader` + 验证一遍。
                    //
                           //2. 统一"最终认定的 token" token 可能来自请求头、Cookie、URL 参数……过滤器是**唯一决定"这次用哪个 token"**的地方，它把结论写进 attribute，后面所有人都读这一份，不会出现"各读各的"混乱。
                    request.setAttribute("jwtToken", token);
                } else {
                    clearSecurityContext();
                    ResponseUtil.writeError(response, ResultCode.TOKEN_ACCESS_FORBIDDEN);
                }
            } else {
                clearSecurityContext();
                ResponseUtil.writeError(response, ResultCode.TOKEN_INVALID);
            }
        } else {
            // 没有获得token ，状态为 ACCESS-UNAUTHORIZED,要清理上下文
            clearSecurityContext();
            //在controller层之外，将过滤器中，错误信息和响应返回体结合，必须要单独处理

            ResponseUtil.writeError(response, ResultCode.ACCESS_UNAUTHORIZED);
            return;
        }
        // 继续过滤器链,走进controller层
        chain.doFilter(request, response);
    }

    // 清理Spring Security上下文，不清理的话，下一个用户可能继承上一个请求的登录态
    private void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }
}
