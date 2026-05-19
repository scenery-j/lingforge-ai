package com.yupi.yuaicodemother.workflow.node;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.action.NodeAction;
import com.yupi.yuaicodemother.constant.AppConstant;
import com.yupi.yuaicodemother.core.AiCodeGeneratorFacade;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.CodeGenWorkflowState;
import com.yupi.yuaicodemother.workflow.WorkflowStreamEvent;
import com.yupi.yuaicodemother.workflow.model.QualityResult;
import lombok.extern.slf4j.Slf4j;
import reactor.core.publisher.Flux;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

/**
 * 调用现有 ReactAgent 代码生成门面。
 */
@Slf4j
public class ReactAgentCodeGenerateNode implements NodeAction {

    private final AiCodeGeneratorFacade aiCodeGeneratorFacade;

    public ReactAgentCodeGenerateNode(AiCodeGeneratorFacade aiCodeGeneratorFacade) {
        this.aiCodeGeneratorFacade = aiCodeGeneratorFacade;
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
        String generatedCodeDir = AppConstant.CODE_OUTPUT_ROOT_DIR + File.separator + codeGenType.getValue() + "_" + appId;
        WorkflowStreamEvent startEvent = WorkflowStreamEvent.step(
                appId,
                codeGenType.getValue(),
                "code_generator",
                CodeGenWorkflowState.currentStepNo(state) + 1,
                "生成项目代码",
                Map.of("codeGenType", codeGenType.getValue())
        );
        Flux<Object> generationStream = Flux.concat(
                        Flux.just(startEvent),
                        aiCodeGeneratorFacade.generateAndSaveCodeStream(userMessage, codeGenType, appId).cast(Object.class)
                )
                .doOnComplete(() -> log.info("工作流代码生成完成，runId={}, generatedCodeDir={}", runId, generatedCodeDir));
        Map<String, Object> result = new HashMap<>();
        result.put(CodeGenWorkflowState.GENERATED_CODE_DIR, generatedCodeDir);
        result.put(CodeGenWorkflowState.CURRENT_STEP, "ReactAgent 代码生成");
        result.put(CodeGenWorkflowState.CURRENT_STEP_NO, CodeGenWorkflowState.currentStepNo(state) + 1);
        result.put(CodeGenWorkflowState.GENERATION_STREAM, generationStream);
        return result;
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
