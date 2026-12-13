package org.example.aispingboot.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import jakarta.validation.Valid;
import org.example.aispingboot.AiService.EmotionAnalysisService;
import org.example.aispingboot.AiService.PsychologicalSupportService;
import org.example.aispingboot.AiService.StructOutPut;
import org.example.aispingboot.DTO.command.ConsultationSessionCreateDTO;
import org.example.aispingboot.DTO.command.ConsultationStreamDTO;
import org.example.aispingboot.DTO.query.ConsultationSessionQueryDTO;
import org.example.aispingboot.DTO.response.ConsultationMessageResponseDTO;
import org.example.aispingboot.DTO.response.EmotionAnalysisDTO;
import org.example.aispingboot.DTO.response.ConsultationSessionResponseDTO;
import org.example.aispingboot.common.Result;
import org.example.aispingboot.common.ResultCode;
import org.example.aispingboot.service.ConsultationSessionService;
import org.example.aispingboot.util.JwtTokenUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.reactive.result.view.Fragment;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.List;
import java.util.Map;


/**
 * AI 心理咨询相关接口
 *
 * 包含：
 *   - 新建会话        POST /session/start
 *   - 流式对话        POST /stream            （SSE，逐字返回）
 *   - 会话列表        GET  /sessions
 *   - 会话内消息      GET  /sessions/{id}/messages
 *   - 删除会话        DELETE /sessions/{id}
 *   - 情绪花园        GET  /session/{id}/emotion
 *
 * 说明：
 *   这些路径都不在 SecurityConfig 的白名单里，所以请求必须带 token；
 *   但"当前用户是谁"仍需要从 token 里解析，所以每个方法都会先调用 currentJwt()。
 */
//ai 对话
@RestController
@RequestMapping("/api/psychological-chat")
public class PsychologicalChat {
    // 日志对象：流式接口里情绪分析失败时记录原因
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(PsychologicalChat.class);

    // AI 对话业务层：新建会话、流式对话
    @Autowired
    private PsychologicalSupportService psychologicalSupportService;

    // 会话业务层：会话列表、消息、删除、情绪读取
    @Autowired
    private ConsultationSessionService consultationSessionService;

    // 情绪分析：流式对话结束后立刻分析情绪，再把 done 发给前端
    @Autowired
    private EmotionAnalysisService emotionAnalysisService;

    /**
     * 新建会话
     * 前端第一次发消息时调用：先建会话拿到真实 id（形如 session_12），
     * 之后前端再用这个 id 调 /stream 继续对话。
     */
    //开始对话
    @PostMapping("/session/start")
    public Result<StructOutPut.StreamChatSession> startSession(@Valid @RequestBody ConsultationSessionCreateDTO createDTO) {
        // 从请求头 token 解析当前用户；解析失败 currentJwt() 返回 null
        DecodedJWT jwt = currentJwt();
        if (jwt == null) {
            // 没登录 / token 无效 → 统一 401 响应
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        // 从 JWT 的 payload 里取用户 id（token 里的 claim）
        Long userId = jwt.getClaim("userId").asLong();
        // 交给业务层建会话，返回给前端的数据见 StructOutPut.StreamChatSession
        StructOutPut.StreamChatSession session = psychologicalSupportService.startSession(userId, createDTO);
        return Result.ok(session);
    }

    /**
     * AI 流式对话接口（SSE）
     * 返回 Flux<ServerSentEvent>：Spring MVC 会自动订阅这条流，并按 text/event-stream 逐条写给浏览器。
     * 注意：方法体只是"搭流水线"，真正开始调用 AI 是在 Spring 订阅之后。
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    //基于springai插件
    public Flux<ServerSentEvent<String>> streamChat(@Valid @RequestBody ConsultationStreamDTO streamDTO) {
        // 获取当前用户：token 由 JwtAuthticationFilter 解析后放进请求属性，这里取出来复用
        String token = JwtTokenUtil.getCurrentToken();
        DecodedJWT jwt = JwtTokenUtil.verifyToken(token);
        Long userId = jwt.getClaim("userId").asLong();

        // 兜底：没解析出用户 id 时，直接返回一条 error 事件（流式接口不能返回普通 Result）
        if (userId == null) {
            return Flux.just(ServerSentEvent.<String>builder()
                    .event("error")
                    .data(JSONUtil.toJsonStr(Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), "用户未登录")))
                    .build());
        }

        // sessionId 形如 session_12，这里转成数据库主键，仅用于情绪分析
        Long dbSessionId = parseSessionId(streamDTO.getSessionId());

        // 开始流式对话
        return psychologicalSupportService.streamPsychologicalChat(streamDTO.getSessionId(), streamDTO.getUserMessage())
                // 把 AI 吐出的每一小段文字，包装成一条 SSE 事件：event=message，data=统一 Result JSON
                // 前端收到后：JSON.parse(event.data).data.content 逐字追加到气泡
                .map(Fragment -> {
                    return ServerSentEvent.<String>builder()
                            .event("message")
                            //`Result`.ok将数据包装成`{code, msg, data}` 结构
                            .data(JSONUtil.toJsonStr(Result.ok(Map.of("content", Fragment, "type", "normal"))))
                            .build();
                })
                // 文本流结束后先跑一次情绪分析，再发 done，
                // 这样前端收到 done 立刻去查情绪花园，拿到的一定是最新分析结果
                // Mono.fromCallable：延迟到"前面的文字流结束"时才执行；不会在方法调用时就跑,它接收一个`Callable` （就是能`return` 一个值的代码块），
                // 把它变成`Mono<ServerSentEvent<String>>` 。

                //- 代码块 正常返回 →`Mono` 发出这个返回值，然后`onComplete` ；
                //- 代码块 抛异常 →`Mono` 发出`onError` ；
                //- 代码块 返回 null →`Mono` 直接`onComplete` （空 Mono，不会发出 null）

                // subscribeOn(boundedElastic)：情绪分析里有 AI 调用 + 数据库写入（阻塞操作），
                //                               放到弹性线程池执行，避免堵住处理网络请求的线程
//
                //Reactor 里只有两种发布者：
                //Flux<T>	0 ~ N 个	水管，一直流
                //Mono<T>	0 或 1 个	一次性包裹，只送一件
                //流式对话返回的是`Flux<String>` ，因为文字一段一段来；情绪分析只产出一个结果（一个 done 事件），所以用`Mono` 。
                .concatWith(Mono.fromCallable(() -> {
                    if (dbSessionId != null) {
                        try {
                            emotionAnalysisService.analyzeAndSave(dbSessionId);
                        } catch (Exception e) {
                            // 情绪分析失败不能影响 done 下发，否则前端会一直停留在“正在输入中”
                            log.error("情绪分析失败，sessionId={}", dbSessionId, e);
                        }
                    }
                    // done 事件：前端据此停止"正在输入中"并刷新情绪花园
                    return ServerSentEvent.<String>builder()
                            .event("done")
                            .data("{}")
                            .build();
                }).subscribeOn(Schedulers.boundedElastic()))//把“情绪分析”这段阻塞代码，从处理网络事件的线程上挪到专门的阻塞线程池里执行
                // 每个事件延迟 50ms 下发，让前端的逐字效果更平滑（不加可能成段"蹦"出来）
                .delayElements(Duration.ofMillis(50)); // 添加延迟确保流式数据的体验
    }

    /**
     * 会话列表
     * 前台传 pageNum/pageSize，后台传 currentPage/size，QueryDTO 里统一兼容
     */
    @GetMapping("/sessions")
    public Result<Page<ConsultationSessionResponseDTO>> sessions(@ModelAttribute ConsultationSessionQueryDTO query) {
        // @ModelAttribute：把 URL 查询参数（?pageNum=1&size=10）自动绑定到 DTO
        DecodedJWT jwt = currentJwt();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }

        // 管理员看全部（可按 userId 过滤），普通用户只看自己的
        // 三元表达式：
        //   管理员   → 用前端传的 userId（null 表示不筛选 = 全部）
        //   普通用户 → 强制用自己的 userId（前端传的 userId 被忽略，防止越权查别人）
        Long queryUserId = isAdmin(jwt) ? query.getUserId() : jwt.getClaim("userId").asLong();

        // resolveCurrent() / resolveSize()：
        //   前端可能传 pageNum/pageSize，也可能传 currentPage/size，
        //   这里统一解析成"第几页、每页几条"，没传就默认 1 和 10。
        // 返回的 Page 里包含 records(当前页数据) / total(总条数) / size / current / pages
        return Result.ok(consultationSessionService.pageSessions(
                query.resolveCurrent(), query.resolveSize(), queryUserId));
    }

    /**
     * 会话内的消息列表
     */
    @GetMapping("/sessions/{sessionId}/messages")
    public Result<List<ConsultationMessageResponseDTO>> messages(@PathVariable Long sessionId) {
        // @PathVariable Long sessionId：Spring 自动把路径里的数字转成 Long；
        // 如果路径传的不是数字（如 abc），Spring 会直接返回 400，不会进这个方法
        DecodedJWT jwt = currentJwt();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        // 权限校验：返回 null 表示有权限，返回 error 表示无权限（见 checkSessionPermission）
        Result<List<ConsultationMessageResponseDTO>> forbidden = checkSessionPermission(jwt, sessionId);
        if (forbidden != null) {
            return forbidden;
        }
        return Result.ok(consultationSessionService.listMessages(sessionId));
    }

    /**
     * 删除会话
     */
    @DeleteMapping("/sessions/{sessionId}")
    public Result<Void> deleteSession(@PathVariable Long sessionId) {
        DecodedJWT jwt = currentJwt();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        // 无权限时 checkSessionPermission 返回非 null，这里统一换成"无权删除此会话"
        Result<List<ConsultationMessageResponseDTO>> forbidden = checkSessionPermission(jwt, sessionId);
        if (forbidden != null) {
            return Result.error(ResultCode.AUTHORIZED_ERROR.getCode(), "无权删除此会话", null);
        }
        // deleteSession 返回 boolean：true=删除成功，false=会话不存在
        if (consultationSessionService.deleteSession(sessionId)) {
            return Result.ok();
        }
        return Result.error(ResultCode.ERROR.getCode(), "会话不存在或已被删除", null);
    }

    /**
     * 情绪花园数据，sessionId 形如 session_12 ，
     */
    @GetMapping("/session/{sessionId}/emotion")
    public Result<EmotionAnalysisDTO> emotion(@PathVariable String sessionId) {
        // 注意这里接收的是 String（带 session_ 前缀），不是 Long
        DecodedJWT jwt = currentJwt();
        if (jwt == null) {
            return Result.error(ResultCode.UNAUTHORIZED.getCode(), ResultCode.UNAUTHORIZED.getMsg(), null);
        }
        // 去除前缀"session_12" → 12；格式不对返回 null → 返回参数错误，而不是抛 500
        Long dbId = parseSessionId(sessionId);
        if (dbId == null) {
            return Result.error(ResultCode.PARAM_INVALID.getCode(), "会话ID格式错误", null);
        }
        // 只能看自己的会话（管理员除外）
        Result<List<ConsultationMessageResponseDTO>> forbidden = checkSessionPermission(jwt, dbId);
        if (forbidden != null) {
            return Result.error(ResultCode.AUTHORIZED_ERROR.getCode(), "无权访问此会话", null);
        }
        // 读取该会话最后一次情绪分析结果（存在 conversation_session.last_emotion_analysis 里）
        return Result.ok(consultationSessionService.getEmotion(dbId));
    }

    // ============ 内部工具方法 ============

    /**
     * 从当前请求里取 token 并验真，解析出 JWT。
     * 任何异常（没 token、过期、签名不对）都返回 null，
     * 这样各个接口统一用 if (jwt == null) 返回 401，不用每个方法都写 try-catch。
     */
    private DecodedJWT currentJwt() {
        try {
            String token = JwtTokenUtil.getCurrentToken();
            return JwtTokenUtil.verifyToken(token);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 是否管理员：约定 roleType = 2 为管理员（1 为普通用户）
     */
    private boolean isAdmin(DecodedJWT jwt) {
        Integer roleType = jwt.getClaim("roleType").asInt();
        return roleType != null && roleType == 2;
    }

    /**
     * 校验"当前用户能否访问某个会话"。
     *
     * 返回值是一个"哨兵"：
     *   - 返回 null            → 有权限，调用方继续往下执行业务
     *   - 返回 Result.error(…) → 无权限/不存在，调用方直接把它作为响应返回
     *
     * 规则：管理员可以访问任何会话；普通用户只能访问自己的会话。
     */
    private Result<List<ConsultationMessageResponseDTO>> checkSessionPermission(DecodedJWT jwt, Long sessionId) {
        // 查这个会话属于哪个用户；为 null 说明会话不存在
        Long ownerId = consultationSessionService.findOwnerId(sessionId);
        if (ownerId == null) {
            return Result.error(ResultCode.ERROR.getCode(), "会话不存在", null);
        }
        // 既不是管理员，又不是会话主人 → 拒绝
        if (!isAdmin(jwt) && !ownerId.equals(jwt.getClaim("userId").asLong())) {
            return Result.error(ResultCode.AUTHORIZED_ERROR.getCode(), "无权访问此会话", null);
        }
        // 走到这里说明有权限
        return null;
    }

    /**
     * 把 "session_12" 解析成数据库主键 12。
     * 兼容不带前缀的 "12"；
     * 数字格式不对时返回 null（而不是抛异常），让调用方决定返回什么错误。
     */
    private Long parseSessionId(String sessionId) {
        if (StrUtil.isBlank(sessionId)) {
            return null;
        }
        // 有前缀就去掉前缀，没有前缀就直接用原字符串
        String idStr = sessionId.startsWith("session_")
                ? sessionId.substring("session_".length())
                : sessionId;
        try {
            return Long.parseLong(idStr);
        } catch (NumberFormatException e) {
            // 例如 "session_abc"：转数字失败，返回 null 交给调用方处理
            return null;
        }
    }
}
