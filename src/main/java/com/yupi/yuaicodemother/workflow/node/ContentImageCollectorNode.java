package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import com.yupi.yuaicodemother.workflow.service.ImageResourceCollector;

import java.util.List;
import java.util.Map;

/**
 * 收集内容图片素材。
 */
public class ContentImageCollectorNode implements NodeAction {

    private final ImageResourceCollector collector;

    public ContentImageCollectorNode(ImageResourceCollector collector) {
        this.collector = collector;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<ImageResource> images = collector.collectContentImages(CodeGenWorkflowState.imagePlan(state).getContentImageTasks());
        return Map.of(
                CodeGenWorkflowState.CONTENT_IMAGES, images,
                CodeGenWorkflowState.CURRENT_STEP, "内容图片收集"
        );
    }
}
