package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageCollectionPlan;
import com.yupi.yuaicodemother.workflow.service.ImagePlanningService;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

/**
 * 生成素材收集计划。
 */
@Slf4j
public class ImagePlanNode implements NodeAction {

    private final ImagePlanningService imagePlanningService;

    public ImagePlanNode(ImagePlanningService imagePlanningService) {
        this.imagePlanningService = imagePlanningService;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String runId = CodeGenWorkflowState.runId(state);
        ImageCollectionPlan plan = imagePlanningService.plan(CodeGenWorkflowState.originalPrompt(state), runId);
        log.info("工作流节点完成：素材规划，runId={}", runId);
        Map<String, Object> result = new HashMap<>(CodeGenWorkflowState.stepEvent(state, "image_plan", "分析需求并规划素材"));
        result.put(CodeGenWorkflowState.IMAGE_PLAN, plan);
        return result;
    }
}
