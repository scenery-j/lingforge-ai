package com.yupi.yuaicodemother.workflow.service;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.alibaba.cloud.ai.graph.RunnableConfig;
import com.alibaba.cloud.ai.graph.agent.ReactAgent;
import com.yupi.yuaicodemother.workflow.model.ImageCollectionPlan;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * 调用素材规划 Agent，并把模型输出解析成工作流计划。
 */
@Slf4j
@Service
public class ImagePlanningService {

    private final ReactAgent imagePlanAgent;

    public ImagePlanningService(@Qualifier("imagePlanAgent") ReactAgent imagePlanAgent) {
        this.imagePlanAgent = imagePlanAgent;
    }

    public ImageCollectionPlan plan(String prompt, String runId) {
        if (StrUtil.isBlank(prompt)) {
            return ImageCollectionPlan.empty();
        }
        try {
            AssistantMessage response = imagePlanAgent.call(prompt, RunnableConfig.builder()
                    .threadId("workflow:image-plan:" + runId)
                    .build());
            String text = response == null ? "" : response.getText();
            if (StrUtil.isBlank(text)) {
                return ImageCollectionPlan.empty();
            }
            ImageCollectionPlan plan = JSONUtil.toBean(extractJson(text), ImageCollectionPlan.class);
            log.info("素材规划完成，runId={}, contentTasks={}, illustrationTasks={}, diagramTasks={}, logoTasks={}",
                    runId,
                    plan.getContentImageTasks() == null ? 0 : plan.getContentImageTasks().size(),
                    plan.getIllustrationTasks() == null ? 0 : plan.getIllustrationTasks().size(),
                    plan.getDiagramTasks() == null ? 0 : plan.getDiagramTasks().size(),
                    plan.getLogoTasks() == null ? 0 : plan.getLogoTasks().size());
            return plan;
        } catch (Exception e) {
            log.warn("素材规划失败，使用空计划，runId={}, error={}", runId, e.getMessage(), e);
            return ImageCollectionPlan.empty();
        }
    }

    private String extractJson(String text) {
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start >= 0 && end > start) {
            return text.substring(start, end + 1);
        }
        return text;
    }
}
