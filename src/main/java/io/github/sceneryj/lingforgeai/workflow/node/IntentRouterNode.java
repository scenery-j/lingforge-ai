package io.github.sceneryj.lingforgeai.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowState;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Graph 内意图路由节点。
 *
 * <p>使用轻量 ChatModel 判断本轮消息意图，输出 general_chat 或 code_generation。
 */
@Slf4j
public class IntentRouterNode implements NodeAction {

    private static final String CODE_GENERATION = "code_generation";
    private static final String GENERAL_CHAT = "general_chat";

    private final ChatModel chatModel;

    public IntentRouterNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        Long appId = CodeGenWorkflowState.appId(state);
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        String projectSummary = CodeGenWorkflowState.projectSummary(state);
        String intent = route(originalPrompt, projectSummary, CodeGenWorkflowState.messages(state));
        log.info("意图路由完成，appId={}, intent={}", appId, intent);

        String summary = "判定本轮意图为 " + intent + "，"
                + (CODE_GENERATION.equals(intent) ? "将进入代码生成/修改流程。" : "将作为普通对话回复。");
        int stepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                appId,
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "intent_router",
                stepNo,
                "分析用户意图",
                Map.of()
        );
        Flux<Object> generationStream = Flux.just(
                stepEvent,
                WorkflowStreamEvent.stepDetail(
                        appId,
                        state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                        "intent_router",
                        stepNo,
                        summary
                )
        ).cast(Object.class);
        Map<String, Object> result = new HashMap<>();
        result.put(CodeGenWorkflowState.INTENT, intent);
        result.put(CodeGenWorkflowState.CURRENT_STEP, "分析用户意图");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, stepNo);
        result.put(CodeGenWorkflowState.GENERATION_STREAM, generationStream);
        return result;
    }

    private String route(String prompt, String projectSummary, List<Message> messages) {
        String context = buildContext(projectSummary, messages);
        String systemText = "你只负责意图分类，必须只输出 code_generation 或 general_chat。";
        String userText = String.format("""
                你是 AI 应用生成平台的对话意图路由器。请判断用户本轮消息是否需要进入代码生成/修改工作流。

                只输出一个英文标签：
                - code_generation：用户要求创建、生成、修改、修复、优化、删除、部署、下载、回退、恢复应用代码/页面/文件/功能/样式/内容。
                - general_chat：用户只是普通问答、闲聊、询问模型身份/能力、解释概念、询问/回忆/总结之前做过什么修改、询问之前说过的信息、告知个人信息偏好，或没有要求改动当前应用。

                项目摘要：%s

                对话上下文：
                %s

                用户消息：%s
                """, projectSummary, context, prompt);

        try {
            ChatResponse response = chatModel.call(new Prompt(List.of(
                    new SystemMessage(systemText),
                    new UserMessage(userText)
            )));
            String text = response == null || response.getResult() == null
                    ? GENERAL_CHAT
                    : response.getResult().getOutput().getText();
            return parseIntent(text);
        } catch (Exception e) {
            log.warn("意图路由调用失败，降级为 code_generation，error={}", e.getMessage());
            return CODE_GENERATION;
        }
    }

    private String buildContext(String projectSummary, List<Message> messages) {
        StringBuilder sb = new StringBuilder();
        if (StrUtil.isNotBlank(projectSummary)) {
            sb.append("项目摘要：").append(projectSummary).append("\n\n");
        }
        int start = Math.max(0, messages.size() - 8);
        for (int i = start; i < messages.size(); i++) {
            Message msg = messages.get(i);
            String text = StrUtil.trim(msg.getText());
            if (StrUtil.isBlank(text)) continue;
            String role = msg.getMessageType() == MessageType.USER ? "用户" : "AI";
            sb.append(role).append("：").append(text).append("\n");
        }
        return sb.toString();
    }

    private String parseIntent(String text) {
        String normalized = text == null ? "" : text.toLowerCase(Locale.ROOT);
        if (normalized.contains(CODE_GENERATION)) return CODE_GENERATION;
        if (normalized.contains(GENERAL_CHAT)) return GENERAL_CHAT;
        return CODE_GENERATION;
    }
}
