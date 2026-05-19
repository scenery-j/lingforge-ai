package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import com.yupi.yuaicodemother.workflow.service.ImageResourceCollector;

import java.util.List;
import java.util.Map;

/**
 * 收集架构图素材。
 */
public class DiagramCollectorNode implements NodeAction {

    private final ImageResourceCollector collector;

    public DiagramCollectorNode(ImageResourceCollector collector) {
        this.collector = collector;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<ImageResource> images = collector.collectDiagrams(CodeGenWorkflowState.imagePlan(state).getDiagramTasks());
        return Map.of(
                CodeGenWorkflowState.DIAGRAMS, images,
                CodeGenWorkflowState.CURRENT_STEP, "架构图收集"
        );
    }
}
