package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.constant.AppConstant;
import com.yupi.yuaicodemother.core.AiCodeGeneratorFacade;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowEventPublisher;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.time.Duration;
import java.util.Map;

/**
 * 调用现有 ReactAgent 代码生成门面。
 */
@Slf4j
public class ReactAgentCodeGenerateNode implements NodeAction {

    private final AiCodeGeneratorFacade aiCodeGeneratorFacade;
    private final CodeGenWorkflowEventPublisher eventPublisher;

    public ReactAgentCodeGenerateNode(AiCodeGeneratorFacade aiCodeGeneratorFacade,
                                      CodeGenWorkflowEventPublisher eventPublisher) {
        this.aiCodeGeneratorFacade = aiCodeGeneratorFacade;
        this.eventPublisher = eventPublisher;
    }

    @Override
    public Map<String, Object> apply(OverAllState state) {
        Long appId = CodeGenWorkflowState.appId(state);
        CodeGenTypeEnum codeGenType = CodeGenWorkflowState.codeGenType(state);
        if (appId == null || codeGenType == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "工作流生成参数不完整");
        }
        String runId = CodeGenWorkflowState.runId(state);
        String userMessage = buildUserMessage(state);
        log.info("工作流开始生成代码，runId={}, appId={}, codeGenType={}", runId, appId, codeGenType.getValue());
        aiCodeGeneratorFacade.generateAndSaveCodeStream(userMessage, codeGenType, appId)
                .doOnNext(chunk -> eventPublisher.emit(runId, chunk))
                .blockLast(Duration.ofMinutes(15));
        String generatedCodeDir = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + codeGenType.getValue() + "_" + appId;
        log.info("工作流代码生成完成，runId={}, generatedCodeDir={}", runId, generatedCodeDir);
        return Map.of(
                CodeGenWorkflowState.GENERATED_CODE_DIR, generatedCodeDir,
                CodeGenWorkflowState.CURRENT_STEP, "ReactAgent 代码生成"
        );
    }

    private String buildUserMessage(OverAllState state) {
        QualityResult qualityResult = CodeGenWorkflowState.qualityResult(state);
        if (qualityResult == null || qualityResult.passed()) {
            return CodeGenWorkflowState.enhancedPrompt(state);
        }
        StringBuilder builder = new StringBuilder(CodeGenWorkflowState.enhancedPrompt(state));
        builder.append("\n\n## 上次生成的代码存在以下问题，请修复\n");
        if (qualityResult.getErrors() != null) {
            qualityResult.getErrors().forEach(error -> builder.append("- ").append(error).append("\n"));
        }
        if (qualityResult.getSuggestions() != null && !qualityResult.getSuggestions().isEmpty()) {
            builder.append("\n## 修复建议\n");
            qualityResult.getSuggestions().forEach(suggestion -> builder.append("- ").append(suggestion).append("\n"));
        }
        return builder.toString();
    }
}
