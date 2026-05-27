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
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * 普通对话节点。
 *
 * <p>不触发代码生成，直接调用 ChatModel 流式回答。
 */
@Slf4j
public class GeneralChatNode implements NodeAction {

    private final ChatModel chatModel;

    public GeneralChatNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        String projectSummary = CodeGenWorkflowState.projectSummary(state);
        var messages = CodeGenWorkflowState.messages(state);

        String context = buildContext(projectSummary, messages);
        String systemText = """
                你是 Codex，运行在 AI 应用生成平台中的编程助手。
                当前用户正在一个已创建的应用对话页里提问。
                如果用户只是普通问答，请直接回答。
                如果用户询问当前应用、之前做过什么、修改过什么、用户之前说过什么，请严格依据对话历史回答。
                如果历史里没有答案，请坦诚说明没有看到相关记录，不要臆测。
                如果用户告知个人信息偏好，请友好确认并告知已记住。
                不要编造文件操作、不要输出生成步骤、不要声称已经修改代码。
                回答保持简洁、自然。
                """;

        String userText = String.format("""
                项目摘要：%s

                对话上下文：
                %s

                用户消息：%s
                """, projectSummary, context, originalPrompt);

        Flux<Object> stream = chatModel.stream(new Prompt(List.of(
                        new SystemMessage(systemText),
                        new UserMessage(userText)
                )))
                .map(response -> {
                    if (response == null || response.getResult() == null) return "";
                    return response.getResult().getOutput().getText();
                })
                .filter(text -> text instanceof String s && !s.isBlank())
                .map(text -> (Object) text)
                .doOnError(error -> log.warn("普通对话流失败，error={}", error.getMessage()));

        int nextStepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                CodeGenWorkflowState.appId(state),
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "general_chat",
                nextStepNo,
                "对话回复",
                Map.of("intent", "general_chat")
        );

        Flux<Object> generationStream = Flux.concat(
                Flux.just(stepEvent),
                stream
        );

        return Map.of(
                CodeGenWorkflowState.CURRENT_STEP, "AI 回复",
                CodeGenWorkflowState.CURRENT_STEP_NO, nextStepNo,
                // 框架会自动订阅 Flux 的值，如果存在多个 Flux 的值也只会订阅第一个
                CodeGenWorkflowState.GENERATION_STREAM, generationStream
        );
    }

    private String buildContext(String projectSummary, List<Message> messages) {
        StringBuilder sb = new StringBuilder();
        if (StrUtil.isNotBlank(projectSummary)) {
            sb.append("项目摘要：").append(projectSummary).append("\n\n");
        }
        int start = Math.max(0, messages.size() - 12);
        for (int i = start; i < messages.size(); i++) {
            Message msg = messages.get(i);
            String text = StrUtil.trim(msg.getText());
            if (StrUtil.isBlank(text)) continue;
            String role = msg.getMessageType() == MessageType.USER ? "用户" : "AI";
            sb.append(role).append("：").append(text).append("\n\n");
        }
        return sb.toString();
    }
}
