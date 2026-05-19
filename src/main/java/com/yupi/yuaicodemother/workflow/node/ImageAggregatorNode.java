package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 聚合并发素材收集结果。
 */
@Slf4j
public class ImageAggregatorNode implements NodeAction {

    @Override
    public Map<String, Object> apply(OverAllState state) {
        List<ImageResource> resources = new ArrayList<>();
        addAll(resources, state.value(CodeGenWorkflowState.CONTENT_IMAGES, List.class).orElse(List.of()));
        addAll(resources, state.value(CodeGenWorkflowState.ILLUSTRATIONS, List.class).orElse(List.of()));
        addAll(resources, state.value(CodeGenWorkflowState.DIAGRAMS, List.class).orElse(List.of()));
        addAll(resources, state.value(CodeGenWorkflowState.LOGOS, List.class).orElse(List.of()));
        log.info("素材聚合完成，runId={}, count={}", CodeGenWorkflowState.runId(state), resources.size());
        return Map.of(
                CodeGenWorkflowState.IMAGE_RESOURCES, resources,
                CodeGenWorkflowState.CURRENT_STEP, "素材聚合"
        );
    }

    private void addAll(List<ImageResource> resources, Collection<?> values) {
        values.stream()
                .filter(ImageResource.class::isInstance)
                .map(ImageResource.class::cast)
                .forEach(resources::add);
    }
}
