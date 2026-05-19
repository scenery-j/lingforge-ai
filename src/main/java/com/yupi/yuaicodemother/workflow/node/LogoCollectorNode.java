package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import com.yupi.yuaicodemother.workflow.service.ImageResourceCollector;

import java.util.List;
import java.util.Map;

/**
 * 收集 Logo 素材。
 */
public class LogoCollectorNode implements NodeAction {

    private final ImageResourceCollector collector;

    public LogoCollectorNode(ImageResourceCollector collector) {
        this.collector = collector;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<ImageResource> images = collector.collectLogos(CodeGenWorkflowState.imagePlan(state).getLogoTasks());
        return Map.of(
                CodeGenWorkflowState.LOGOS, images,
                CodeGenWorkflowState.CURRENT_STEP, "Logo 收集"
        );
    }
}
