package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import lombok.extern.slf4j.Slf4j;

/**
 * 意图条件路由。
 *
 * <p>根据 intent_router 节点输出的 intent 字段决定下一步：
 * general_chat → 普通对话，code_generation → 需求分析链路。
 */
@Slf4j
public class IntentRoute implements EdgeAction {

    @Override
    public String apply(OverAllState state) {
        String intent = CodeGenWorkflowState.intent(state);
        log.info("意图路由决策，intent={}", intent);
        return "code_generation".equals(intent) ? "code_generation" : "general_chat";
    }
}
