package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import com.yupi.yuaicodemother.workflow.service.ImageResourceCollector;

import java.util.List;
import java.util.Map;

/**
 * 收集插画素材。
 */
public class IllustrationCollectorNode implements NodeAction {

    private final ImageResourceCollector collector;

    public IllustrationCollectorNode(ImageResourceCollector collector) {
        this.collector = collector;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<ImageResource> images = collector.collectIllustrations(CodeGenWorkflowState.imagePlan(state).getIllustrationTasks());
        return Map.of(
                CodeGenWorkflowState.ILLUSTRATIONS, images,
                CodeGenWorkflowState.CURRENT_STEP, "插画收集"
        );
    }
}
