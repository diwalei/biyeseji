package org.example.aispingboot.AiService;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.example.aispingboot.DTO.response.EmotionAnalysisDTO;
import org.example.aispingboot.entity.ConsultationMessage;
import org.example.aispingboot.entity.ConsultationSession;
import org.example.aispingboot.mapper.ConsultationMessageMapper;
import org.example.aispingboot.mapper.ConsultationSessionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 每轮对话结束后，让大模型分析一次用户情绪，写回 conversation_session.last_emotion_analysis，
 * 前台「情绪花园」读的就是这个字段。
 *
 * 整体思路：
 *   聊天记录（数据库） → 拼成一段文字 → 交给大模型 → 模型返回 JSON → 存回数据库
 *
 * 为什么用 ChatModel 而不是聊天里的 ChatClient：
 *   - ChatClient 是高层封装，带"记忆"和"流式输出"，适合聊天
 *   - 这里只需要"一次性给我一份完整的 JSON"，不需要记忆、不需要流式
 *   - 所以用更底层的 ChatModel.call()，同步阻塞，拿到完整结果再解析
 */
@Service
public class EmotionAnalysisService {

    // 日志对象：分析失败时记 warn，方便排查；但异常不能往外抛，否则会打断聊天流程
    private static final Logger log = LoggerFactory.getLogger(EmotionAnalysisService.class);

    // 一次分析只用最近这几条消息：
    //   1) 聊天越长，发给模型的 token 越多，越费钱
    //   2) 情绪看"近期"比看"最早"更有意义
    private static final int RECENT_MESSAGE_LIMIT = 10;

    // Spring AI 的底层模型接口（相当于"直接调用大模型"的入口）
    // call(prompt)：同步调用，线程会等模型把整个回答生成完才返回
    @Autowired
    private ChatModel chatModel;

    // Mapper 是 MyBatis-Plus 的数据访问接口（类似 DAO）
    // 继承 BaseMapper 后就自带 selectById / selectList / updateById 等方法，不用自己写 SQL
    // 这个 Mapper 操作 conversation_session 表（会话表）
    @Autowired
    private ConsultationSessionMapper sessionMapper;

    // 这个 Mapper 操作 conversation_message 表（消息表）
    @Autowired
    private ConsultationMessageMapper messageMapper;

    /**
     * 分析指定会话并落库，失败不抛异常（分析失败不该影响用户聊天）
     * 流程：查会话 → 拼最近对话 → 调模型 → 解析 JSON → 写回会话表 → 打消息标签
     */
    public void analyzeAndSave(Long sessionId) {
        // 整个方法包在 try-catch 里：
        // 情绪分析属于"附加功能"，即使模型超时/解析失败/数据库出错，
        // 也只记日志，绝不能让正在聊天的用户收到报错
        try {
            // selectById：按主键查一行，等价 SQL：SELECT * FROM conversation_session WHERE id = ?
            ConsultationSession session = sessionMapper.selectById(sessionId);
            if (session == null) {
                // 会话不存在（可能已被删除），没什么可分析的，直接结束
                return;
            }

            // 把该会话最近 10 条消息拼成一段纯文本（见下面的 buildConversation）
            String conversation = buildConversation(sessionId);
            if (conversation.isBlank()) {
                // 一条消息都没有（或内容全是空白），不调模型，省一次 token
                return;
            }

            // 调大模型。callModel 内部是阻塞的，返回模型输出的"原始文本"
            // 原始文本可能是纯 JSON，也可能带解释文字、```json 代码块
            String raw = callModel(conversation);

            // 把原始文本解析成 EmotionAnalysisDTO 对象（parse 里做了容错和范围限制）
            EmotionAnalysisDTO dto = parse(raw);

            // Hutool 的 JSONObject 相当于一个 Map<String, Object>
            // 这里把 DTO 的 7 个字段逐个塞进去，最后 toString() 就是一整段 JSON 字符串
            // 之所以存成一个 JSON 字符串：会话表没有为这 7 个字段各建一列，而是一个 text 字段装整份结果
            JSONObject json = new JSONObject();
            json.set("primaryEmotion", dto.getPrimaryEmotion());                    // 主导情绪，如"焦虑"
            json.set("emotionScore", dto.getEmotionScore());                        // 情绪分 0-100
            json.set("isNegative", dto.getIsNegative());                            // 是否负面
            json.set("riskLevel", dto.getRiskLevel());                              // 风险等级 0-3
            json.set("suggestion", dto.getSuggestion());                            // 温暖建议
            json.set("improvementSuggestions", dto.getImprovementSuggestions());    // 治愈小行动（数组）
            json.set("riskDescription", dto.getRiskDescription());                  // 风险提示

            // 构造一个"只带要更新字段"的实体对象。
            // 为什么可以只设置 3 个字段？
            //   MyBatis-Plus 的 updateById 默认只把"非 null 的字段"拼进 UPDATE 语句，
            //   所以没设置的字段（标题、用户 id 等）不会被更新，更不会被清空。
            //   SQL 大概是：UPDATE conversation_session
            //                SET last_emotion_analysis = ?, last_emotion_updated_at = ?
            //                WHERE id = ?
            ConsultationSession update = ConsultationSession.builder()
                    .id(sessionId)                                  // 主键：定位更新哪一行
                    .lastEmotionAnalysis(json.toString())           // JSONObject → JSON 字符串
                    .lastEmotionUpdatedAt(LocalDateTime.now())      // 分析时间
                    .build();
            sessionMapper.updateById(update);

            // 顺手把情绪标签写到"用户最后一条消息"上（见下面的 tagLastUserMessage）
            // 这样后台看消息列表时，每条用户消息都能直接看到当时的情绪
            tagLastUserMessage(sessionId, dto.getPrimaryEmotion());
        } catch (Exception e) {
            // 只记 warn 日志（带上 sessionId 方便排查），不往外抛
            log.warn("情绪分析失败，sessionId={}", sessionId, e);
        }
    }

    /**
     * 取会话最近 10 条消息，拼成一段供模型分析的文本
     */
    private String buildConversation(Long sessionId) {
        // LambdaQueryWrapper 是 MyBatis-Plus 的"条件构造器"，
        // 用方法引用（ConsultationMessage::getSessionId）指定字段，避免手写字段名字符串写错。
        //
        // 下面这一串等价于 SQL：
        //   SELECT * FROM consultation_message
        //   WHERE session_id = ?
        //   ORDER BY created_at DESC, id DESC
        //   LIMIT 10
        //
        // 为什么先"倒序"再 LIMIT：
        //   SQL 的 LIMIT 只能从结果集开头取。要先按"新→旧"排序，
        //   LIMIT 10 才能拿到"最新的 10 条"；如果正序取，拿到的是"最早的 10 条"。
        List<ConsultationMessage> messages = messageMapper.selectList(
                new LambdaQueryWrapper<ConsultationMessage>()
                        .eq(ConsultationMessage::getSessionId, sessionId)        // WHERE session_id = ?
                        .orderByDesc(ConsultationMessage::getCreatedAt)          // ORDER BY created_at DESC
                        .orderByDesc(ConsultationMessage::getId)                 // 时间相同时再按 id 倒序，保证顺序稳定
                        .last("limit " + RECENT_MESSAGE_LIMIT));                 // 在 SQL 末尾拼 "limit 10"
        // 说明：last() 是直接拼 SQL 片段。这里拼的是常量 10，不存在 SQL 注入风险；
        //       如果拼的是前端传的值，就必须改成参数绑定。

        if (messages.isEmpty()) {
            return "";
        }

        // 上一步查出来是"新→旧"，但模型读对话应该按"旧→新"，所以复制一份再正序排序。
        // 复制一份（new ArrayList<>(...)）而不是直接排原 List，是为了不修改查询结果对象。
        List<ConsultationMessage> ordered = new ArrayList<>(messages);
        // Comparator 的规则：返回负数 → a 排前面；返回正数 → b 排前面；返回 0 → 顺序不变
        ordered.sort((a, b) -> {
            if (a.getCreatedAt() == null || b.getCreatedAt() == null) {
                return 0;   // 时间缺失时不比较，避免空指针异常
            }
            return a.getCreatedAt().compareTo(b.getCreatedAt());   // 时间早的排前面
        });

        // StringBuilder：拼接字符串比用 "+" 更高效（"+" 每次都会创建新字符串对象）
        StringBuilder sb = new StringBuilder();
        for (ConsultationMessage message : ordered) {
            // senderType：1=用户，2=AI助手。
            // 为什么不写 getSenderType() == 1？
            //   因为 getSenderType() 返回的是 Integer 对象，== 比较的是"对象地址"，
            //   数值相同不代表地址相同；equals 才是比较数值。写成 Integer.valueOf(1).equals(...) 最稳。
            String speaker = Integer.valueOf(1).equals(message.getSenderType()) ? "用户" : "AI助手";
            String content = message.getContent();
            if (content == null) {
                continue;   // 没有内容的脏数据直接跳过
            }
            // 单条超过 300 字就截断：避免一条超长消息把 token 预算全吃掉
            if (content.length() > 300) {
                content = content.substring(0, 300) + "...";   // substring(0,300) = 取前 300 个字符
            }
            // 拼成一行："用户：xxx" 或 "AI助手：xxx"，每条一行
            sb.append(speaker).append("：").append(content).append("\n");
        }
        return sb.toString();
    }

    /**
     * 同步调用大模型：SystemMessage 定任务和输出格式，UserMessage 给待分析对话
     */
    private String callModel(String conversation) {
        // Prompt = 这一次要发给模型的"全部输入"，由两部分组成：
        //   ① 消息列表（List<Message>）
        //        SystemMessage：系统提示词，相当于"任务说明书"，告诉模型"你是情绪分析器，必须输出 JSON"
        //        UserMessage  ：用户侧内容，这里放"待分析的对话文本"
        //   ② 模型参数（OpenAiChatOptions）
        Prompt prompt = new Prompt(
                List.of(
                        new SystemMessage(PromptManage.EMOTION_ANALYSIS_SYSTEM_PROMPT),  // 分析规则 + 要求输出 JSON
                        new UserMessage("以下是需要分析的对话：\n" + conversation)          // 真正要分析的文本
                ),
                OpenAiChatOptions.builder()
                        // temperature：随机程度，范围一般 0~2。
                        //   越低越"守规矩"、输出越稳定（适合分析类任务）；越高越发散（适合创作）。
                        .temperature(0.2)
                        // maxTokens：最多生成多少个 token，防止模型啰嗦、控制成本
                        .maxTokens(400)
                        .build());

        // call：同步（阻塞）调用。线程会停在这一行，直到模型把整个回答生成完才继续。
        // 正因为是阻塞的，pychologiclChat .java ,Controller 那边用 subscribeOn(boundedElastic) 把它挪到别的线程池，
        // 避免堵住处理网络请求的线程。
        ChatResponse response = chatModel.call(prompt);

        // 返回值是嵌套结构：ChatResponse → getResult() → getOutput() → getText()
        // 任何一层是 null 都说明没拿到内容，返回空字符串，让 parse 走"默认值"逻辑
        if (response == null
                || response.getResult() == null
                || response.getResult().getOutput() == null) {
            return "";
        }
        return response.getResult().getOutput().getText();   // 模型输出的纯文本
    }

    /**
     * 解析模型返回的 JSON，兼容被 ```json 包裹、前后带解释文字的情况
     * 解析不到或字段缺失时，保留 DTO 里的默认值（中性 / 50 分 / 0 风险）
     */
    private EmotionAnalysisDTO parse(String raw) {
        // EmotionAnalysisDTO 的字段本身带默认值：
        //   primaryEmotion="中性"、emotionScore=50、isNegative=false、riskLevel=0 ...
        // 所以即使模型漏字段，前端也不会拿到 null
        EmotionAnalysisDTO dto = new EmotionAnalysisDTO();
        if (raw == null || raw.isBlank()) {
            return dto;
        }

        String text = raw.trim();
        // 模型实际返回经常不是"纯 JSON"，而是：
        //   好的，分析结果如下：
        //   ```json
        //   {"primaryEmotion":"焦虑", ...}
        //   ```
        // 所以要把 {...} 这一段抠出来：
        //   indexOf('{')      = 从左往右找第一个 { 的位置（找不到返回 -1）
        //   lastIndexOf('}')  = 从右往左找最后一个 } 的位置
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            // 没有成对的 { }，说明模型没按 JSON 输出，直接返回默认值
            return dto;
        }

        try {
            // substring(start, end + 1)：包含 start，不包含 end+1 → 正好把 {...} 完整截出来
            // JSONUtil.parseObj：Hutool 提供的"JSON 字符串 → JSONObject"
            JSONObject json = JSONUtil.parseObj(text.substring(start, end + 1));

            // 每一个字段都先 containsKey 判断：
            //   模型给了 → 覆盖 DTO 的默认值
            //   模型没给 → 保留默认值（避免把字段设成 null，导致前端模板报错）
            if (json.containsKey("primaryEmotion")) {
                // getStr：取字符串
                dto.setPrimaryEmotion(json.getStr("primaryEmotion"));
            }
            // clamp：把数值限制在 0-100，防止模型返回 999 之类的越界值
            if (json.containsKey("emotionScore")) {
                dto.setEmotionScore(clamp(json.getInt("emotionScore"), 0, 100));
            }
            if (json.containsKey("isNegative")) {
                // getBool：取布尔值（true/false）
                dto.setIsNegative(json.getBool("isNegative"));
            }
            // riskLevel 只允许 0-3（0正常 1关注 2预警 3危机）
            if (json.containsKey("riskLevel")) {
                dto.setRiskLevel(clamp(json.getInt("riskLevel"), 0, 3));
            }
            if (json.containsKey("suggestion")) {
                dto.setSuggestion(json.getStr("suggestion"));
            }
            if (json.containsKey("riskDescription")) {
                dto.setRiskDescription(json.getStr("riskDescription"));
            }
            // getBeanList：把 JSON 数组（["散步","写日记"]）转成 List<String>
            if (json.containsKey("improvementSuggestions")) {
                dto.setImprovementSuggestions(json.getBeanList("improvementSuggestions", String.class));
            }
        } catch (Exception e) {
            // 模型返回的不是合法 JSON（少括号、用了单引号等），记日志并返回当前 DTO（默认值）
            log.warn("情绪分析结果解析失败，原始返回：{}", raw);
        }
        return dto;
    }

    /**
     * 把数值限制在 [min, max] 区间内，防止模型返回越界值
     */
    private Integer clamp(Integer value, int min, int max) {
        if (value == null) {
            return min;   // 模型没给值时用最小值（而不是 null）
        }
        // 例：value=999、min=0、max=100
        //   Math.min(100, 999) = 100
        //   Math.max(0, 100)   = 100
        return Math.max(min, Math.min(max, value));
    }

    /**
     * 给该会话"最后一条用户消息"打上情绪标签（emotion_tag），
     * 这样后台查看消息列表时能直接看到当时的情绪
     */
    private void tagLastUserMessage(Long sessionId, String emotion) {
        // 查询条件等价 SQL：
        //   SELECT * FROM consultation_message
        //   WHERE session_id = ? AND sender_type = 1   （1=用户）
        //   ORDER BY created_at DESC, id DESC
        //   LIMIT 1
        // 即：这个会话里"用户发的"最后一条消息（避免误标到 AI 的回复）
        List<ConsultationMessage> lastUserMessages = messageMapper.selectList(
                new LambdaQueryWrapper<ConsultationMessage>()
                        .eq(ConsultationMessage::getSessionId, sessionId)
                        .eq(ConsultationMessage::getSenderType, 1)
                        .orderByDesc(ConsultationMessage::getCreatedAt)
                        .orderByDesc(ConsultationMessage::getId)
                        .last("limit 1"));
        if (lastUserMessages.isEmpty()) {
            return;   // 没有用户消息（理论上不会），直接结束
        }
        // 只构造"主键 + emotion_tag"两个字段：
        // updateById 只会更新非 null 字段，所以这条消息的其他内容不会被改动
        ConsultationMessage update = ConsultationMessage.builder()
                .id(lastUserMessages.get(0).getId())   // 要更新哪一行
                .emotionTag(emotion)                   // 要写入的情绪标签
                .build();
        messageMapper.updateById(update);
    }
}
