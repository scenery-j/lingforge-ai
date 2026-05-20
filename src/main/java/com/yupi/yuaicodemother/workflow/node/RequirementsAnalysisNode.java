package com.yupi.yuaicodemother.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.MessageType;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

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
        String requirements = analyzeRequirements(originalPrompt, context);
        log.info("需求分析完成，appId={}, length={}", appId, requirements.length());

        int nextStepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                appId,
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "requirements_analysis",
                nextStepNo,
                "分析用户需求",
                Map.of("summary", StrUtil.maxLength(requirements, 200))
        );

        return Map.of(
                CodeGenWorkflowState.REQUIREMENTS, requirements,
                CodeGenWorkflowState.CURRENT_STEP, "分析用户需求",
                CodeGenWorkflowState.CURRENT_STEP_NO, nextStepNo,
                CodeGenWorkflowState.WORKFLOW_EVENTS, List.of(stepEvent),
                CodeGenWorkflowState.GENERATION_STREAM, Flux.just(stepEvent)
        );
    }

    private String analyzeRequirements(String prompt, String context) {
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

        try {
            ChatResponse response = chatModel.call(new Prompt(List.of(
                    new SystemMessage(systemText),
                    new UserMessage(userText)
            )));
            return response == null || response.getResult() == null
                    ? ""
                    : StrUtil.blankToDefault(response.getResult().getOutput().getText(), "");
        } catch (Exception e) {
            log.warn("需求分析调用失败，error={}", e.getMessage());
            return "需求分析失败：" + e.getMessage();
        }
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
