package com.yupi.yuaicodemother.workflow.node;

import cn.hutool.core.util.StrUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.WorkflowStreamEvent;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * 方案规划节点。
 *
 * <p>基于需求分析结果，输出 Vue3 技术实现方案（组件树、路由、数据流）。
 */
@Slf4j
public class PlanDesignNode implements NodeAction {

    private final ChatModel chatModel;

    public PlanDesignNode(ChatModel chatModel) {
        this.chatModel = chatModel;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        Long appId = CodeGenWorkflowState.appId(state);
        String requirements = CodeGenWorkflowState.requirements(state);
        String designDecisions = CodeGenWorkflowState.designDecisions(state);

        String plan = designPlan(requirements, designDecisions);
        log.info("方案规划完成，appId={}, length={}", appId, plan.length());

        int nextStepNo = CodeGenWorkflowState.currentStepNo(state) + 1;
        WorkflowStreamEvent stepEvent = WorkflowStreamEvent.step(
                appId,
                state.value(CodeGenWorkflowState.CODE_GEN_TYPE, ""),
                "plan_design",
                nextStepNo,
                "设计技术方案",
                Map.of("summary", StrUtil.maxLength(plan, 200))
        );

        return Map.of(
                CodeGenWorkflowState.PLAN, plan,
                CodeGenWorkflowState.CURRENT_STEP, "设计技术方案",
                CodeGenWorkflowState.CURRENT_STEP_NO, nextStepNo,
                CodeGenWorkflowState.WORKFLOW_EVENTS, List.of(stepEvent),
                CodeGenWorkflowState.GENERATION_STREAM, Flux.just(stepEvent)
        );
    }

    private String designPlan(String requirements, String designDecisions) {
        String systemText = "你是资深 Vue3 前端架构师。请用中文输出技术实现方案，简洁、可执行。";
        String userText = String.format("""
                你是资深 Vue3 前端架构师。基于需求分析结果，请输出技术实现方案。

                ## 需求分析
                %s

                ## 已有设计决策
                %s

                请输出：
                ## 技术方案
                整体思路（2-3 句）。

                ## 组件树
                列出需要的组件层级。

                ## 路由设计
                如有新增页面，列出路由路径和对应组件。

                ## 数据流
                状态管理方案和 API 调用设计。

                ## 文件清单
                列出需要创建/修改的所有文件及其用途。
                """, requirements, StrUtil.blankToDefault(designDecisions, "无（新项目）"));

        try {
            ChatResponse response = chatModel.call(new Prompt(List.of(
                    new SystemMessage(systemText),
                    new UserMessage(userText)
            )));
            return response == null || response.getResult() == null
                    ? ""
                    : StrUtil.blankToDefault(response.getResult().getOutput().getText(), "");
        } catch (Exception e) {
            log.warn("方案规划调用失败，error={}", e.getMessage());
            return "方案规划失败：" + e.getMessage();
        }
    }
}
