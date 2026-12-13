package org.example.aispingboot.config;

import cn.hutool.core.text.AntPathMatcher;
import org.example.aispingboot.util.JwtAuthticationFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
//引入安全插件后，进行安全配置，这段代码是「 谁可以免登录访问、谁必须带 token 」的全部规则
public class SecurityConfig {
//  路径匹配器
    private static final AntPathMatcher antPathMatcher = new AntPathMatcher();

//    定义两份白名单（全公开 / 仅 GET 公开）；② 提供`isPublicRequest()` 给 JWT 过滤器复用；
//    ③ 装配一条"无状态 + JWT 过滤器在前 + 默认拒绝"的安全链。
    // 完全公开的路径（任何请求方法都可以匿名访问）
    private static final String[] PUBLIC_PATHS = {
            "/",
            "/error",
            "/files/**",
            "/api/test",
            "/api/user/login",
            "/api/user/add",
            // 接口文档（Knife4j / springdoc）
            "/doc.html",
            "/webjars/**",
            "/swagger-ui.html",
            "/swagger-ui/**",
            "/swagger-resources/**",
            "/v3/api-docs/**"
    };

    // 只公开 GET 的路径：前台知识库游客可读，后台的增删改仍然要登录
    private static final String[] PUBLIC_GET_PATHS = {
            "/api/knowledge/article/**",
            "/api/knowledge/category/**",
    };

    /**
     * JWT 过滤器是否需要跳过该请求（注意要结合请求方法判断）
     */
    public static boolean isPublicRequest(jakarta.servlet.http.HttpServletRequest request) {
        String requestUri = request.getRequestURI();
        if (matchAny(PUBLIC_PATHS, requestUri)) {
            return true;
        }
        // 只对 GET 放行，否则后台的 POST/PUT/DELETE 会绕过鉴权
        return HttpMethod.GET.matches(request.getMethod()) && matchAny(PUBLIC_GET_PATHS, requestUri);
    }
// 遍历匹配
    private static boolean matchAny(String[] patterns, String requestUri) {
        for (String pattern : patterns) {
            if (antPathMatcher.match(pattern, requestUri)) {
                return true;
            }
        }
        return false; // 全部没命中 → 不是公开路径
    }

    @Bean
    public JwtAuthticationFilter jwtAuthticationFilter() {
        return new JwtAuthticationFilter();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                // 禁用CSRF保护 （API服务通常不需要）CSRF 攻击利用的是 浏览器自动携带 Cookie 项目用 JWT，token 放在请求头里
                .csrf(AbstractHttpConfigurer::disable)
                // 配置会话管理为无状态（JWT需要）
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // 配置请求的授权规则
                .authorizeHttpRequests(auth -> auth
                        // 知识库的读接口匿名可访问 ，只读的GET接口
                        .requestMatchers(HttpMethod.GET, PUBLIC_GET_PATHS).permitAll()
                        // 其他公开路径，公开接口
                        .requestMatchers(PUBLIC_PATHS).permitAll()
                        // 其余请求都需要认证
                        .anyRequest().authenticated()
                )

                // 添加JWT认证过滤器Spring Security 内部是一条过滤器链。
                // 这一行把自定义过滤器插在"用户名密码认证过滤器" 之前 ，必须先解析 token 再鉴权，否则鉴权时永远看不到登录信息
                .addFilterBefore(jwtAuthticationFilter(), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
