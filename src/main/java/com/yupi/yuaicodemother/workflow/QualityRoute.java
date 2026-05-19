package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;

/**
 * 质量检查后的条件路由。
 */
@Slf4j
public class QualityRoute implements EdgeAction {

    @Override
    public String apply(OverAllState state) {
        QualityResult qualityResult = CodeGenWorkflowState.qualityResult(state);
        int retryCount = CodeGenWorkflowState.retryCount(state);
        CodeGenTypeEnum codeGenType = CodeGenWorkflowState.codeGenType(state);
        if (qualityResult != null && !qualityResult.passed()) {
            if (retryCount <= CodeGenWorkflowState.MAX_RETRY_COUNT) {
                log.info("质量检查未通过，进入重试，runId={}, retryCount={}",
                        CodeGenWorkflowState.runId(state), retryCount);
                return "retry";
            }
            log.warn("质量检查未通过且已达到最大重试次数，结束工作流，runId={}, retryCount={}",
                    CodeGenWorkflowState.runId(state), retryCount);
            return "finish";
        }
        if (codeGenType == CodeGenTypeEnum.VUE_PROJECT) {
            return "build";
        }
        return "skip_build";
    }
}
