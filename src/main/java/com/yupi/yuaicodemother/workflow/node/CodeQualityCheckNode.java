package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.QualityResult;
import com.yupi.yuaicodemother.workflow.service.CodeQualityService;
import lombok.extern.slf4j.Slf4j;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 检查生成代码质量。
 */
@Slf4j
public class CodeQualityCheckNode implements NodeAction {

    private final CodeQualityService codeQualityService;

    public CodeQualityCheckNode(CodeQualityService codeQualityService) {
        this.codeQualityService = codeQualityService;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        String runId = CodeGenWorkflowState.runId(state);
        String generatedCodeDir = state.value(CodeGenWorkflowState.GENERATED_CODE_DIR, "");
        QualityResult result = codeQualityService.check(generatedCodeDir, runId);
        int retryCount = CodeGenWorkflowState.retryCount(state);
        String failureStage = "";
        String failureFingerprint = "";
        int sameFailureCount = 0;
        if (!result.passed()) {
            retryCount++;
            failureStage = "quality";
            failureFingerprint = buildQualityFingerprint(result);
            sameFailureCount = nextSameFailureCount(state, failureStage, failureFingerprint);
        }
        log.info("工作流质量检查完成，runId={}, passed={}, retryCount={}", runId, result.passed(), retryCount);
        Map<String, Object> nodeResult = new HashMap<>(CodeGenWorkflowState.stepEvent(state, "code_quality_check", "检查生成结果"));
        nodeResult.put(CodeGenWorkflowState.QUALITY_RESULT, result);
        nodeResult.put(CodeGenWorkflowState.RETRY_COUNT, retryCount);
        if (!result.passed()) {
            nodeResult.put(CodeGenWorkflowState.LAST_FAILURE_STAGE, failureStage);
            nodeResult.put(CodeGenWorkflowState.LAST_FAILURE_FINGERPRINT, failureFingerprint);
            nodeResult.put(CodeGenWorkflowState.SAME_FAILURE_COUNT, sameFailureCount);
        }
        return nodeResult;
    }

    private String buildQualityFingerprint(QualityResult result) {
        List<String> errors = result.getErrors();
        if (errors == null || errors.isEmpty()) {
            return "quality:unknown";
        }
        return String.join(" | ", errors).trim();
    }

    private int nextSameFailureCount(OverAllState state, String failureStage, String failureFingerprint) {
        if (failureStage.equals(CodeGenWorkflowState.lastFailureStage(state))
                && failureFingerprint.equals(CodeGenWorkflowState.lastFailureFingerprint(state))) {
            return CodeGenWorkflowState.sameFailureCount(state) + 1;
        }
        return 1;
    }
}
