package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.EdgeAction;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;

/**
 * 质量检查后的条件路由。
 */
@Slf4j
public class QualityRoute implements EdgeAction {

    private static final int MAX_SAME_FAILURE_COUNT = 2;

    @Override
    public String apply(OverAllState state) {
        QualityResult qualityResult = CodeGenWorkflowState.qualityResult(state);
        int retryCount = CodeGenWorkflowState.retryCount(state);
        int sameFailureCount = CodeGenWorkflowState.sameFailureCount(state);
        CodeGenTypeEnum codeGenType = CodeGenWorkflowState.codeGenType(state);
        if (qualityResult != null && !qualityResult.passed()) {
            if (sameFailureCount >= MAX_SAME_FAILURE_COUNT) {
                log.warn("质量检查连续命中相同失败，停止重试，runId={}, retryCount={}, sameFailureCount={}",
                        CodeGenWorkflowState.runId(state), retryCount, sameFailureCount);
                return "finish";
            }
            if (retryCount < CodeGenWorkflowState.MAX_RETRY_COUNT) {
                log.info("质量检查未通过，进入重试，runId={}, retryCount={}",
                        CodeGenWorkflowState.runId(state), retryCount);
                return "retry";
            }
            log.warn("质量检查未通过且已达到最大重试次数，结束工作流，runId={}, retryCount={}",
                    CodeGenWorkflowState.runId(state), retryCount);
            return "finish";
        }
        if (codeGenType == CodeGenTypeEnum.VUE_PROJECT && !CodeGenWorkflowState.buildSuccess(state)) {
            if (sameFailureCount >= MAX_SAME_FAILURE_COUNT) {
                log.warn("构建连续命中相同失败，停止重试，runId={}, retryCount={}, sameFailureCount={}",
                        CodeGenWorkflowState.runId(state), retryCount, sameFailureCount);
                return "finish";
            }
            // Vue 构建节点会先把本次失败计入 retryCount，这里使用 <= 保证首次构建失败仍然有一次回修机会。
            if (retryCount < CodeGenWorkflowState.MAX_RETRY_COUNT) {
                log.info("项目构建失败，回到生成节点进行修复，runId={}, retryCount={}",
                        CodeGenWorkflowState.runId(state), retryCount);
                return "retry";
            }
            log.warn("项目构建失败且已达到最大重试次数，结束工作流，runId={}, retryCount={}",
                    CodeGenWorkflowState.runId(state), retryCount);
            return "finish";
        }
        if (codeGenType == CodeGenTypeEnum.VUE_PROJECT) {
            return "build";
        }
        return "skip_build";
    }
}
