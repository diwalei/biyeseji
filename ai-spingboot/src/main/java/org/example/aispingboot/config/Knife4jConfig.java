package org.example.aispingboot.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 接口文档配置：Knife4j（增强版 Swagger UI）
 * 启动后访问 http://localhost:1236/doc.html
 * 原本的 OpenAPI JSON：http://localhost:1236/v3/api-docs
 */
@Configuration
public class Knife4jConfig {

    private static final String SECURITY_SCHEME_NAME = "token";

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("心理健康助手 API")
                        .description("情绪日记、心理AI咨询、知识库、用户管理、数据看板接口文档。\n\n"
                                + "调用需要登录态的接口时，先调 /api/user/login 拿到 token，"
                                + "再点右上角「Authorize」把 token 填进去即可。")
                        .version("1.0.0")
                        .contact(new Contact().name("宁渡课堂")))
                // 统一使用请求头 token 传 JWT，与前端 axios 拦截器保持一致
                .components(new Components()
                        .addSecuritySchemes(SECURITY_SCHEME_NAME, new SecurityScheme()
                                .name("token")
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .description("登录接口返回的 JWT")))
                .addSecurityItem(new SecurityRequirement().addList(SECURITY_SCHEME_NAME));
    }
}
