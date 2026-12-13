package org.example.aispingboot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;

/**
 * 把上传目录映射成 /files/** 静态资源，
 * 数据库中存的是 /files/xxx/yyy.png，前端用 fileBaseUrl + 该路径访问图片
 */
@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${app.upload.path:./files/}")
    private String uploadPath;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String absolute = new File(uploadPath).getAbsolutePath().replace("\\", "/");
        if (!absolute.endsWith("/")) {
            absolute = absolute + "/";
        }
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + absolute);
    }
}
