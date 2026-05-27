package io.github.sceneryj.lingforgeai.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.GraphResponse;
import com.alibaba.cloud.ai.graph.NodeOutput;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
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
import java.util.concurrent.atomic.AtomicReference;

/**
 * 需求分析节点。
 *
 * <p>分析用户本轮需求，拆解功能点，输出结构化需求分析结果。
 */
@Slf4j
public class RequirementsAnalysisNode implements NodeAction {

    private final ChatModel chatModel;

    public RequirementsAnalysisNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        Long appId = CodeGenWorkflowState.appId(state);
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        String projectSummary = CodeGenWorkflowState.projectSummary(state);
        String designDecisions = CodeGenWorkflowState.designDecisions(state);

        String context = buildContext(projectSummary, designDecisions, CodeGenWorkflowState.messages(state));
        Prompt prompt = buildPrompt(originalPrompt, context);
        AtomicReference<StringBuilder> requirementsBuffer = new AtomicReference<>(new StringBuilder());

        int nextStepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                appId,
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "requirements_analysis",
                nextStepNo,
                "分析用户需求",
                Map.of()
        );
        String codeGenType = state.value(CodeGenWorkflowState.CODE_GEN_TYPE, "");
        Flux<GraphResponse<NodeOutput>> generationStream = Flux.concat(
                Flux.just(toGraphResponse(state, "requirements_analysis", stepEvent)),
                chatModel.stream(prompt)
                        .map(response -> response == null || response.getResult() == null
                                ? ""
                                : StrUtil.nullToDefault(response.getResult().getOutput().getText(), ""))
                        .filter(StrUtil::isNotBlank)
                        .map(chunk -> {
                            requirementsBuffer.get().append(chunk);
                            return toGraphResponse(state, "requirements_analysis",
                                    WorkflowStreamEvent.stepDetail(appId, codeGenType, "requirements_analysis", nextStepNo, chunk));
                        })
                        .doOnError(error -> log.warn("需求分析流失败，appId={}, error={}", appId, error.getMessage()))
                        .onErrorResume(error -> {
                            String fallback = "需求分析失败：" + error.getMessage();
                            requirementsBuffer.get().append(fallback);
                            return Flux.just(toGraphResponse(state, "requirements_analysis",
                                    WorkflowStreamEvent.stepDetail(appId, codeGenType, "requirements_analysis", nextStepNo, fallback)));
                        }),
                Flux.defer(() -> {
                    String requirements = requirementsBuffer.get().toString();
                    log.info("需求分析完成，appId={}, length={}", appId, requirements.length());
                    return Flux.just(GraphResponse.done(Map.of(CodeGenWorkflowState.REQUIREMENTS, requirements)));
                })
        );

        return Map.of(
                CodeGenWorkflowState.CURRENT_STEP, "分析用户需求",
                CodeGenWorkflowState.CURRENT_STEP_NO, nextStepNo,
                CodeGenWorkflowState.GENERATION_STREAM, generationStream
        );
    }

    private Prompt buildPrompt(String prompt, String context) {
        String systemText = "你是资深产品需求分析师。请用中文输出结构化需求分析。";
        String userText = String.format("""
                你是资深产品需求分析师。用户正在迭代一个 Vue3 Web 应用，请分析本轮需求。

                ## 项目背景
                %s

                ## 用户需求
                %s

                请输出：
                ## 需求理解
                用 2-3 句话总结核心需求。

                ## 功能点拆解
                - 功能点 1
                - 功能点 2

                ## 影响范围
                需要修改的文件/组件，以及不需要改动的地方。

                ## 注意事项
                边界条件和应该考虑的交互。
                """, context, prompt);

        return new Prompt(List.of(
                new SystemMessage(systemText),
                new UserMessage(userText)
        ));
    }

    private GraphResponse<NodeOutput> toGraphResponse(OverAllState state, String node, WorkflowStreamEvent event) {
        return GraphResponse.of(new StreamingOutput<>(event, node, state));
    }

    private String buildContext(String projectSummary, String designDecisions, List<Message> messages) {
        StringBuilder sb = new StringBuilder();
        if (StrUtil.isNotBlank(projectSummary)) {
            sb.append("当前项目摘要：").append(projectSummary).append("\n");
        }
        if (StrUtil.isNotBlank(designDecisions)) {
            sb.append("设计决策：").append(designDecisions).append("\n");
        }
        sb.append("\n对话历史：\n");
        int start = Math.max(0, messages.size() - 10);
        for (int i = start; i < messages.size(); i++) {
            Message msg = messages.get(i);
            String text = StrUtil.trim(msg.getText());
            if (StrUtil.isBlank(text)) continue;
            String role = msg.getMessageType() == MessageType.USER ? "用户" : "AI";
            sb.append(role).append("：").append(StrUtil.maxLength(text, 500)).append("\n");
        }
        return sb.toString();
    }
}
