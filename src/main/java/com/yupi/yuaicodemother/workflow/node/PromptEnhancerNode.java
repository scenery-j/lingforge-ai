package com.yupi.yuaicodemother.workflow.node;

import cn.hutool.core.collection.CollUtil;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 根据素材资源增强用户提示词。
 */
@Slf4j
public class PromptEnhancerNode implements NodeAction {

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String originalPrompt = CodeGenWorkflowState.originalPrompt(state);
        List<?> resources = state.value(CodeGenWorkflowState.IMAGE_RESOURCES, List.class).orElse(List.of());
        StringBuilder builder = new StringBuilder(originalPrompt);
        if (CollUtil.isNotEmpty(resources)) {
            builder.append("\n\n## 可用素材资源\n请在生成应用时合理使用以下素材：\n");
            resources.stream()
                    .filter(ImageResource.class::isInstance)
                    .map(ImageResource.class::cast)
                    .forEach(resource -> builder.append("- ")
                            .append(resource.category()).append("：")
                            .append(resource.description()).append("（")
                            .append(resource.url()).append("）\n"));
        }
        String enhancedPrompt = builder.toString();
        log.info("提示词增强完成，runId={}, length={}", CodeGenWorkflowState.runId(state), enhancedPrompt.length());
        Map<String, Object> result = new HashMap<>(CodeGenWorkflowState.stepEvent(state, "prompt_enhancer", "整理生成上下文"));
        result.put(CodeGenWorkflowState.ENHANCED_PROMPT, enhancedPrompt);
        return result;
    }
}
