package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

class PromptEnhancerNodeTest {

    @Test
    void appendImageResourcesWhenPresent() {
        OverAllState state = new OverAllState(Map.of(
                CodeGenWorkflowState.ORIGINAL_PROMPT, "生成博客",
                CodeGenWorkflowState.IMAGE_RESOURCES, List.of(
                        new ImageResource("content", "首页图", "https://example.com/a.jpg"))
        ));

        Map<String, Object> result = new PromptEnhancerNode().apply(state);

        String enhancedPrompt = (String) result.get(CodeGenWorkflowState.ENHANCED_PROMPT);
        Assertions.assertTrue(enhancedPrompt.contains("生成博客"));
        Assertions.assertTrue(enhancedPrompt.contains("可用素材资源"));
        Assertions.assertTrue(enhancedPrompt.contains("https://example.com/a.jpg"));
    }
}
