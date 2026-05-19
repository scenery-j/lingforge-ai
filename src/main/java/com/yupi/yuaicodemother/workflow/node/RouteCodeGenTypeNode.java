package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.ai.AiCodeGenTypeRoutingService;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.Map;

/**
 * 再次由 AI 路由确认代码生成类型。
 */
@Slf4j
public class RouteCodeGenTypeNode implements NodeAction {

    private final AiCodeGenTypeRoutingService routingService;

    public RouteCodeGenTypeNode(AiCodeGenTypeRoutingService routingService) {
        this.routingService = routingService;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        CodeGenTypeEnum routedType = routingService.routeCodeGenType(CodeGenWorkflowState.originalPrompt(state));
        log.info("工作流路由完成，runId={}, codeGenType={}", CodeGenWorkflowState.runId(state), routedType.getValue());
        Map<String, Object> result = new HashMap<>(CodeGenWorkflowState.stepEvent(state, "router", "确认项目生成模式"));
        result.put(CodeGenWorkflowState.CODE_GEN_TYPE, routedType.getValue());
        return result;
    }
}
