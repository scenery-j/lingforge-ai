package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.KeyStrategy;
import com.alibaba.cloud.ai.graph.KeyStrategyFactory;
import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.state.strategy.ReplaceStrategy;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import com.yupi.yuaicodemother.workflow.model.ImageCollectionPlan;
import com.yupi.yuaicodemother.workflow.model.ImageResource;
import com.yupi.yuaicodemother.workflow.model.QualityResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 代码生成工作流状态键定义和类型化读写工具。
 */
public final class CodeGenWorkflowState {

    public static final String RUN_ID = "runId";
    public static final String APP_ID = "appId";
    public static final String ORIGINAL_PROMPT = "originalPrompt";
    public static final String ENHANCED_PROMPT = "enhancedPrompt";
    public static final String CODE_GEN_TYPE = "codeGenType";
    public static final String IMAGE_PLAN = "imagePlan";
    public static final String CONTENT_IMAGES = "contentImages";
    public static final String ILLUSTRATIONS = "illustrations";
    public static final String DIAGRAMS = "diagrams";
    public static final String LOGOS = "logos";
    public static final String IMAGE_RESOURCES = "imageResources";
    public static final String GENERATED_CODE_DIR = "generatedCodeDir";
    public static final String BUILD_RESULT_DIR = "buildResultDir";
    public static final String BUILD_SUCCESS = "buildSuccess";
    public static final String BUILD_ERROR_MESSAGE = "buildErrorMessage";
    public static final String QUALITY_RESULT = "qualityResult";
    public static final String RETRY_COUNT = "retryCount";
    public static final String LAST_FAILURE_STAGE = "lastFailureStage";
    public static final String LAST_FAILURE_FINGERPRINT = "lastFailureFingerprint";
    public static final String SAME_FAILURE_COUNT = "sameFailureCount";
    public static final String ERROR_MESSAGE = "errorMessage";
    public static final String CURRENT_STEP = "currentStep";
    public static final String CURRENT_STEP_NO = "currentStepNo";
    public static final String WORKFLOW_EVENTS = "workflowEvents";
    public static final String GENERATION_STREAM = "generationStream";

    public static final int MAX_RETRY_COUNT = 1;

    private CodeGenWorkflowState() {
    }

    public static KeyStrategyFactory keyStrategyFactory() {
        return () -> {
            HashMap<String, KeyStrategy> strategies = new HashMap<>();
            for (String key : List.of(
                    RUN_ID, APP_ID, ORIGINAL_PROMPT, ENHANCED_PROMPT, CODE_GEN_TYPE,
                    IMAGE_PLAN, CONTENT_IMAGES, ILLUSTRATIONS, DIAGRAMS, LOGOS, IMAGE_RESOURCES,
                    GENERATED_CODE_DIR, BUILD_RESULT_DIR, BUILD_SUCCESS, BUILD_ERROR_MESSAGE, QUALITY_RESULT, RETRY_COUNT,
                    LAST_FAILURE_STAGE, LAST_FAILURE_FINGERPRINT, SAME_FAILURE_COUNT,
                    ERROR_MESSAGE, CURRENT_STEP, CURRENT_STEP_NO, WORKFLOW_EVENTS, GENERATION_STREAM)) {
                strategies.put(key, new ReplaceStrategy());
            }
            return strategies;
        };
    }

    public static Map<String, Object> initialState(String runId,
                                                   Long appId,
                                                   String originalPrompt,
                                                   CodeGenTypeEnum codeGenType) {
        return Map.of(
                RUN_ID, runId,
                APP_ID, appId,
                ORIGINAL_PROMPT, originalPrompt,
                ENHANCED_PROMPT, originalPrompt,
                CODE_GEN_TYPE, codeGenType.getValue(),
                RETRY_COUNT, 0,
                SAME_FAILURE_COUNT, 0,
                CURRENT_STEP, "初始化",
                CURRENT_STEP_NO, 0
        );
    }

    public static Long appId(OverAllState state) {
        Object value = state.value(APP_ID, Object.class).orElse(null);
        if (value instanceof Number number) {
            return number.longValue();
        }
        if (value instanceof String text) {
            return Long.parseLong(text);
        }
        return null;
    }

    public static String runId(OverAllState state) {
        return state.value(RUN_ID, "");
    }

    public static String originalPrompt(OverAllState state) {
        return state.value(ORIGINAL_PROMPT, "");
    }

    public static String enhancedPrompt(OverAllState state) {
        return state.value(ENHANCED_PROMPT, originalPrompt(state));
    }

    public static CodeGenTypeEnum codeGenType(OverAllState state) {
        return CodeGenTypeEnum.getEnumByValue(state.value(CODE_GEN_TYPE, ""));
    }

    public static int retryCount(OverAllState state) {
        Object value = state.value(RETRY_COUNT, Object.class).orElse(0);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            return Integer.parseInt(text);
        }
        return 0;
    }

    public static int currentStepNo(OverAllState state) {
        Object value = state.value(CURRENT_STEP_NO, Object.class).orElse(0);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            return Integer.parseInt(text);
        }
        return 0;
    }

    public static ImageCollectionPlan imagePlan(OverAllState state) {
        return state.value(IMAGE_PLAN, ImageCollectionPlan.class).orElse(ImageCollectionPlan.empty());
    }

    public static QualityResult qualityResult(OverAllState state) {
        return state.value(QUALITY_RESULT, QualityResult.class).orElse(null);
    }

    public static boolean buildSuccess(OverAllState state) {
        Object value = state.value(BUILD_SUCCESS, Object.class).orElse(Boolean.TRUE);
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof String text) {
            return Boolean.parseBoolean(text);
        }
        return true;
    }

    public static String buildErrorMessage(OverAllState state) {
        return state.value(BUILD_ERROR_MESSAGE, "");
    }

    public static String lastFailureStage(OverAllState state) {
        return state.value(LAST_FAILURE_STAGE, "");
    }

    public static String lastFailureFingerprint(OverAllState state) {
        return state.value(LAST_FAILURE_FINGERPRINT, "");
    }

    public static int sameFailureCount(OverAllState state) {
        Object value = state.value(SAME_FAILURE_COUNT, Object.class).orElse(0);
        if (value instanceof Number number) {
            return number.intValue();
        }
        if (value instanceof String text) {
            return Integer.parseInt(text);
        }
        return 0;
    }

    public static Map<String, Object> step(String step) {
        return Map.of(CURRENT_STEP, step);
    }

    public static Map<String, Object> stepEvent(OverAllState state, String node, String title) {
        int stepNo = currentStepNo(state) + 1;
        WorkflowStreamEvent event = WorkflowStreamEvent.step(
                appId(state),
                state.value(CODE_GEN_TYPE, ""),
                node,
                stepNo,
                title,
                Map.of("title", title)
        );
        return Map.of(
                CURRENT_STEP, title,
                CURRENT_STEP_NO, stepNo,
                WORKFLOW_EVENTS, List.of(event)
        );
    }
}
