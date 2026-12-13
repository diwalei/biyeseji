package org.example.aispingboot.util;

import ch.qos.logback.core.util.StringUtil;
import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import jakarta.servlet.http.HttpServletRequest;
import lombok.Getter;
import org.example.aispingboot.config.JwtConfig;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Date;

/**
 * JWT 工具类：负责 token 的「生成、提取、解析、校验」。
 *
 * 为什么全是 static 方法？
 *   这些操作不依赖对象状态，写成静态方法方便在过滤器、Controller、Service 里直接调用。
 *
 * 为什么还要实现 ApplicationContextAware？
 *   静态方法里不能直接用 @Resource 注入 Bean，
 *   所以启动时先把 Spring 容器存到静态变量里，
 *   之后就能通过 applicationContext.getBean(...) 拿到 JwtConfig（密钥、过期时间）。
 *
 * JWT 的结构（三段，用 . 分隔）：
 *   header.payload.signature
 *   例：eyJhbGciOiJIUzI1NiJ9.eyJ1c2VySWQiOjEsInJvbGVUeXBlIjoyfQ.xxxxx
 *   - header   ：算法信息
 *   - payload  ：我们的数据（userId/username/roleType/exp...），只是 Base64 编码，能被解开看，不能放密码
 *   - signature：用密钥对前两段算出的签名，防止内容被篡改
 */
@Component
public class JwtTokenUtil implements ApplicationContextAware {

    /** 签发者标识，生成和校验时必须一致（防止拿别的系统签发的 token 来用） */
    private static final String ISSUER = "mental-health-assistant";

    /** 启动时由 Spring 注入的容器引用，供静态方法获取 Bean */
    private static ApplicationContext applicationContext;

    /**
     * Spring 启动时会自动调用这个方法，把容器存起来。
     * 之后静态方法里就能用 applicationContext.getBean(...) 了。
     */
    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
        JwtTokenUtil.applicationContext = applicationContext;
    }

    /**
     * 从 Spring 容器里取出 JwtConfig（application.yml 中 jwt.* 的配置）。
     * 包含：secret（密钥）、expiration（过期毫秒数）等。
     */
    private static JwtConfig getJwtConfig() {
        return applicationContext.getBean(JwtConfig.class);
    }

    /**
     * 生成 token。
     *
     * @param userId   用户 id，写进 payload，后续请求靠它识别"是谁"
     * @param username 用户名，写进 payload，方便日志/展示
     * @param roleType 角色类型（1=普通用户，2=管理员），写进 payload，用于权限判断
     * @return 三段式 JWT 字符串
     */
    public static String generateToken(Long userId, String username, Integer roleType) {
        try {
            // 1. 读取配置：密钥和过期时长都来自 application.yml，不硬编码在代码里
            JwtConfig jwtConfig = getJwtConfig();

            // 2. 选择签名算法：HMAC256（对称加密，服务端用同一个密钥签发和校验）
            Algorithm algorithm = Algorithm.HMAC256(jwtConfig.getSecret());

            // 3. 计算过期时刻 = 当前时间 + 配置的有效期（毫秒）
            Date expiration = new Date(System.currentTimeMillis() + jwtConfig.getExpiration());

            // 4. 组装 payload 并签名
            String token = JWT.create()
                    .withClaim("userId", userId)        // 自定义字段：用户 id
                    .withClaim("username", username)    // 自定义字段：用户名
                    .withClaim("roleType", roleType)    // 自定义字段：角色
                    .withExpiresAt(expiration)          // 标准字段 exp：过期时间，过期后校验会失败
                    .withIssuedAt(new Date())           // 标准字段 iat：签发时间
                    .withIssuer(ISSUER)                 // 标准字段 iss：签发者
                    .sign(algorithm);                   // 用密钥算出第三段签名
            return token;
        } catch (Exception e) {
            // 生成失败通常意味着配置有问题（如 secret 为空），属于系统级错误
            throw new RuntimeException("生成token 失败: " + e);
        }
    }

    /**
     * 从请求头里提取 token。
     * 项目约定：请求头名字就叫 token（不是 Authorization: Bearer xxx）。
     *
     * @return token 字符串；没有则返回 null
     */
    public static String extractTokenFromRequest(HttpServletRequest request) {
        if (request == null) {
            return null;
        }

        // 读取请求头 "token"
        String tokenHeader = request.getHeader("token");
        // hasText：非 null、非空串、非纯空白
        if (StringUtils.hasText(tokenHeader)) {
            return tokenHeader;
        }
        return null;
    }

    /**
     * 获取当前请求的 token。
     * 适用场景：Service / 工具类里拿不到 HttpServletRequest 参数时。
     *
     * 原理：Spring 在处理请求前，会把 request 绑定到当前线程（ThreadLocal），
     *      通过 RequestContextHolder 就能取回来。
     * 注意：只在请求处理线程里有效；异步线程、定时任务里会拿到 null。
     */
    public static String getCurrentToken() {
        // ① 取当前线程绑定的请求上下文（没有则为 null）
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        if (attributes != null) {
            // ② 取出 HttpServletRequest
            HttpServletRequest request = attributes.getRequest();

            // ③ 优先读过滤器存进去的属性 jwtToken（JwtAuthticationFilter 里 setAttribute 的那个）
            String token = (String) request.getAttribute("jwtToken");
            if (token != null) {
                return token;
            }

            // ④ 备用：属性没有（例如没经过过滤器），退回去读请求头
            String headerToken = extractTokenFromRequest(request);
            return headerToken;
        }
        return null;
    }

    /**
     * 校验 token 并取出业务字段，是过滤器实际调用的入口。
     *
     * 两层校验：
     *   第一层 verifyToken：验签、验过期、验签发者（不通过会抛异常）
     *   第二层 字段检查：userId / username / roleType 必须都有
     *
     * @return 三个字段齐全时返回 TokenVerificationResult；缺字段返回 null
     */
    public static TokenVerificationResult validateToken(String token) {
        // 第一层：验真（签名/过期/签发者），失败会抛 JWTVerificationException
        DecodedJWT jwt = verifyToken(token);

        // 第二层：从 payload 里读业务字段
        Long userId = jwt.getClaim("userId").asLong();
        String username = jwt.getClaim("username").asString();

        // 角色类型：兼容两种存法
        //   数字 2   → asInt() 成功
        //   字符串 "2" → asInt() 抛异常，走 catch 再转成 Integer
        Integer roleType = null;
        try {
            roleType = jwt.getClaim("roleType").asInt();
        } catch (Exception e) {
            String roleTypeStr = jwt.getClaim("roleType").asString();
            if (StringUtils.hasText(roleTypeStr)) {
                roleType = Integer.valueOf(roleTypeStr);
            }
        }

        // 三个关键字段都有，才认为是可用的登录态
        if (userId != null && StringUtils.hasText(username) && roleType != null) {
            return new TokenVerificationResult(userId, username, roleType, true);
        }
        return null;
    }

    /**
     * 验证 token 是否「真实、未过期、由本系统签发」，通过则返回解码后的 payload。
     *
     * verifier.verify(token) 内部做四件事，任一失败都会抛 JWTVerificationException 的子类：
     *   ① 格式校验：能不能拆成三段、Base64 能否解码          → JWTDecodeException
     *   ② 签名校验：用密钥重算签名，和第三段比对              → SignatureVerificationException（被篡改）
     *   ③ 过期校验：当前时间是否已超过 exp                    → TokenExpiredException
     *   ④ 签发者校验：iss 是否等于 ISSUER                     → IncorrectClaimException
     *
     * @throws JWTVerificationException token 为空或校验不通过
     */
    public static DecodedJWT verifyToken(String token) {
        if (!StringUtils.hasText(token)) {
            throw new JWTVerificationException("Token不能为空");
        }

        // 用同一套密钥和签发者要求构建校验器
        JwtConfig jwtConfig = getJwtConfig();
        Algorithm algorithm = Algorithm.HMAC256(jwtConfig.getSecret());
        JWTVerifier verifier = JWT.require(algorithm)
                .withIssuer(ISSUER)
                .build();

        // 校验并解码；失败会抛异常，成功返回 DecodedJWT（可继续 getClaim）
        return verifier.verify(token);
    }

    /**
     * token 校验通过后的结果封装。
     * 不可变对象：字段 final + 只有 getter，避免被调用方修改。
     */
    @Getter
    public static class TokenVerificationResult {
        /** 用户 id */
        private final Long userId;
        /** 用户名 */
        private final String username;
        /** 角色类型：1 普通用户，2 管理员 */
        private final Integer roleType;
        /** 是否校验通过（目前调用方只在 true 时使用） */
        private final boolean valid;

        public TokenVerificationResult(Long userId, String username, Integer roleType, boolean valid) {
            this.userId = userId;
            this.username = username;
            this.roleType = roleType;
            this.valid = valid;
        }
    }
}
