package org.example.aispingboot.AiService;

import org.example.aispingboot.DTO.command.ConsultationSessionCreateDTO;
import org.example.aispingboot.DTO.response.ConsultationMessageResponseDTO;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.service.ConsultationMessageService;
import org.example.aispingboot.service.ConsultationSessionService;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.ArrayList;
import java.util.List;

@Service
public class PsychologicalSupportService {
    @Autowired
    @Qualifier("open-ai")  //配置模型类型
    private ChatClient chatClient; //创建聊天客户端

    @Autowired
    private ChatMemory chatMemory;

    @Autowired
    private ConsultationSessionService consultationSessionService;

    @Autowired
    private ConsultationMessageService consultationMessageService;

    public StructOutPut.StreamChatSession startSession(Long userId, ConsultationSessionCreateDTO createDTO) {
        // 创建数据库会话记录
        ConsultationSession consultationSession = consultationSessionService.createSession(userId, createDTO);

        // 将初始用户消息保存到Message表
        consultationMessageService.saveUserMessage(consultationSession.getId(), createDTO.getInitialMessage(), null);

        // 创建会话信息，返回前端的数据
        String sessionId = "session_" + consultationSession.getId();
        return new StructOutPut.StreamChatSession(
                sessionId,
                userId,
                //用户输入内容
                createDTO.getInitialMessage(),
                System.currentTimeMillis(),
                System.currentTimeMillis() + 86400000L, // 24小时超时时间
                //对话数量
                1,

                "ACTIVE"
        );
    }

    public Flux<String> streamPsychologicalChat(String sessionId, String userMessage) {
        // 创建响应流
        return Flux.create(sink -> {
            // sink.next("数据1") // 发布数据
            // sink.complete(); // 完成流
            // sink.error(exception); // 发布错误
            Long dbSessionId = extractSessionId(sessionId);
            if (dbSessionId == null) {
                sink.error(new RuntimeException("会话ID格式错误"));
                return;
            }
            //添加判断主要是为了数据的健壮性，防止出错程序进行不下去
            // 是否为初始消息
            boolean isInitialMessage = false;
            // 检查是否为初始消息，避免重复保存，因为创建session时保存了一次
            Integer messageCount = consultationMessageService.getMessageCountBySessionId(dbSessionId);
            //把该会话的"最后一条消息"取出来，看看它是不是用户刚刚发的这句话。
            if (messageCount == 1) {
               ConsultationMessageResponseDTO lastMessage = consultationMessageService.getLastMessageBySessionId(dbSessionId);
                if (lastMessage != null && lastMessage.getSenderType() == 1 && userMessage.equals(lastMessage.getContent())) {
                    isInitialMessage = true;
                }
            }
            if (!isInitialMessage) {
                // 保存用户消息到数据库
                consultationMessageService.saveUserMessage(dbSessionId, userMessage, null);
            }

            // 进行流式对话
            // 生成对话记忆管理
            String conversationId = "conversation_" + sessionId;
            // 构建系统提示词
            List<Message> userMessages = new ArrayList<>();
            userMessages.add(new UserMessage(userMessage));
            // 存进记忆，按 conversationId 分桶
            //因为大模型本身 没有记忆 ，每次调用都是"失忆"的。要让它记得前面聊过什么，就得每次把历史一起发过去。
            chatMemory.add(conversationId, userMessages);
            //系统提示词，显式传入的`SystemMessage` 通常优先，`配置中defaultSystem` 是“没指定时”的兜底
            Prompt prompt = new Prompt(List.of(
                    new SystemMessage(PromptManage.PSYCHOLOGICAL_SUPPORT_SYSTEM_PROMPT)
            ));

            //用于存储AI完成的响应, // 用来攒完整回复，最后存库
            StringBuilder fullResponse = new StringBuilder();

            // 使用chatClient发送消息到Open AI
            chatClient.prompt(prompt)
                    .user(userMessage)
                    //记忆体idAdvisor 的作用 `chatClient.prompt(...)` 时，它会自动从`ChatMemory` 里把历史消息取出来，
                    // 调用模型之前：按 conversationId从记忆桶 取出历史消息 → 拼到本次 Prompt 前面
                    //模型返回之后：把本轮消息写回记忆
                    .advisors(advisorSpec -> advisorSpec.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .stream()
                    //流式返回的每一块其实是`ChatResponse` ，里面除了文字还有 token 用量、模型名、结束原因等元数据
                    .content()
                    //相当于只保留`getResult().getOutput().getText()` 那一部分也就是“一段一段的字符串Flux<string>”。后面的`Fragment` 就是这里的每一段。
                    .doOnNext(Fragment -> {
                        fullResponse.append(Fragment);
                        //对外发布 数据
                        sink.next(Fragment);
                    })
                    //每来一小段文字	攒进 fullResponse + sink.next 推给前端
                    .doOnComplete(() -> {
                        String completeRes = fullResponse.toString();
                        // 将AI返回的内容保存到数据库
                        consultationMessageService.saveAimessage(dbSessionId, completeRes, "openai");
                        // 添加AI回复到chatMemory- `AssistantMessage` 是 Spring AI 的消息类型，代表“AI 说的”。
                        //- `conversationId` 是`"conversation_session_37"` ，按会话分桶。
                        //- `ChatMemory` 要求`List<Message>` ，所以即使只有一条也得包成 List。
                        //为什么必须存？因为 下一轮对话时，Advisor 会从记忆里取出历史拼到请求前面 。如果这里不存 AI 的话，模型下一轮只记得“用户说过什么”，不记得“自己回答过什么”，对话会前后矛盾。
                        List<Message> aiMessages = new ArrayList<>();
                        aiMessages.add(new AssistantMessage(completeRes));
                        chatMemory.add(conversationId, aiMessages);

                        sink.complete();
                    })//所有文字都到了	完整回复存库、写记忆、sink.complete()
                    .doOnError(error -> {
                        sink.error(error);
                    })
                    .subscribe();
            // 订阅并启动流- 创建一个 Subscriber；
//            - 从链的 末端往上游 逐层回调`subscribe` ，把订阅信号传上去；
//            - 最终传到数据源，数据源开始请求 AI、开始产出；
//            - 数据从上游往 下游 流回来，经过每一层登记好的回调。
        });
    }

    // 获取参数中的sessionId，去除前缀
    public Long extractSessionId(String sessionId) {
        if (sessionId != null && sessionId.startsWith("session_")) {
            String idStr = sessionId.substring("session_".length());
            return Long.parseLong(idStr);
        }
        return null;
    }
}
