package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class ImageAggregatorNodeTest {

    @Test
    void aggregateParallelImageResults() {
        ImageResource content = new ImageResource("content", "hero", "https://example.com/hero.jpg");
        ImageResource logo = new ImageResource("logo", "brand", "https://example.com/logo.svg");
        OverAllState state = new OverAllState(Map.of(
                CodeGenWorkflowState.RUN_ID, "test-run",
                CodeGenWorkflowState.CONTENT_IMAGES, List.of(content),
                CodeGenWorkflowState.LOGOS, List.of(logo)
        ));

        Map<String, Object> result = new ImageAggregatorNode().apply(state);

        List<?> resources = (List<?>) result.get(CodeGenWorkflowState.IMAGE_RESOURCES);
        Assertions.assertEquals(2, resources.size());
        Assertions.assertTrue(resources.contains(content));
        Assertions.assertTrue(resources.contains(logo));
    }

    @Test
    void aggregateEmptyResults() {
        OverAllState state = new OverAllState(Map.of(CodeGenWorkflowState.RUN_ID, "test-run"));

        Map<String, Object> result = new ImageAggregatorNode().apply(state);

        List<?> resources = (List<?>) result.get(CodeGenWorkflowState.IMAGE_RESOURCES);
        Assertions.assertTrue(resources.isEmpty());
    }
}
