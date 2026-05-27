package io.github.sceneryj.lingforgeai.workflow;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * 将 Graph 内部事件转换为前端可见的稳定事件契约。
 *
 * <p>内部事件可以包含模型 token、工具参数和执行细节；客户端只关心聊天文本、阶段、
 * 文件变更、完成和错误。所有聊天 SSE 都必须经过这里降噪。</p>
 */
@Component
public class ClientWorkflowEventMapper {

    public static final String MESSAGE_DELTA = "message_delta";
    public static final String STEP = "step";
    public static final String STEP_DETAIL = "step_detail";
    public static final String FILE_CHANGED = "file_changed";
    public static final String DONE = "done";
    public static final String ERROR = "error";

    private static final String NODE_GENERAL_CHAT = "general_chat";
    private static final String NODE_LOAD_MEMORY = "load_memory";
    private static final String NODE_INTENT_ROUTER = "intent_router";
    private static final String EVENT_STREAM_TEXT = "stream_text";
    private static final String EVENT_STEP = "chat_step";
    private static final String EVENT_STEP_DETAIL = "step_detail";
    private static final String EVENT_BUILD_STATUS = "build_status";
    private static final String EVENT_FILE_OPERATION = "file_operation";
    private static final String EVENT_ERROR = "app_error";
    private static final String EVENT_DONE = "generation_done";

    public WorkflowStreamEvent toClientEvent(WorkflowStreamEvent event, boolean compactCodeOutput) {
        if (event == null) {
            return null;
        }
        return switch (StrUtil.blankToDefault(event.eventType(), "")) {
            case EVENT_STREAM_TEXT -> toMessageDelta(event);
            case EVENT_STEP, EVENT_BUILD_STATUS -> toStep(event);
            case EVENT_STEP_DETAIL -> toStepDetail(event);
            case EVENT_FILE_OPERATION -> toFileChanged(event);
            case EVENT_ERROR -> toError(event);
            case EVENT_DONE -> null;
            default -> null;
        };
    }

    public WorkflowStreamEvent done(Long appId, String codeGenType) {
        return WorkflowStreamEvent.builder()
                .eventId(newEventId())
                .eventType(DONE)
                .appId(appId)
                .codeGenType(codeGenType)
                .displayText("")
                .payload(Map.of("success", true))
                .persistable(false)
                .build();
    }

    private WorkflowStreamEvent toMessageDelta(WorkflowStreamEvent event) {
        if (shouldHideMessageDelta(event)) {
            return null;
        }
        return clientBuilder(event, MESSAGE_DELTA)
                .displayText(event.displayText())
                .payload(Map.of())
                .build();
    }

    private boolean shouldHideMessageDelta(WorkflowStreamEvent event) {
        if (NODE_GENERAL_CHAT.equals(event.node())) {
            return event.displayText() == null || event.displayText().isEmpty();
        }
        return StrUtil.isBlank(event.displayText()) || shouldHideStreamText(event);
    }

    private boolean shouldHideStreamText(WorkflowStreamEvent event) {
        String text = StrUtil.trim(event.displayText());
        if (NODE_GENERAL_CHAT.equals(event.node())) {
            return false;
        }
        return StrUtil.startWith(text, "{")
                || StrUtil.startWith(text, "[")
                || StrUtil.startWith(text, "```");
    }

    private WorkflowStreamEvent toStep(WorkflowStreamEvent event) {
        if (shouldHideInternalStep(event)) {
            return null;
        }
        String title = resolveStepTitle(event);
        if (StrUtil.isBlank(title)) {
            return null;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("title", title);
        if (event.stepNo() != null) {
            payload.put("stepNo", event.stepNo());
        }
        Object success = event.payload() == null ? null : event.payload().get("success");
        if (success != null) {
            payload.put("success", success);
        }
        return clientBuilder(event, STEP)
                .displayText(title)
                .payload(payload)
                .build();
    }

    private WorkflowStreamEvent toStepDetail(WorkflowStreamEvent event) {
        if (shouldHideInternalStep(event)) {
            return null;
        }
        if (StrUtil.isBlank(event.displayText())) {
            return null;
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        if (event.stepNo() != null) {
            payload.put("stepNo", event.stepNo());
        }
        return clientBuilder(event, STEP_DETAIL)
                .displayText(event.displayText())
                .payload(payload)
                .build();
    }

    private boolean shouldHideInternalStep(WorkflowStreamEvent event) {
        String node = StrUtil.blankToDefault(event.node(), "");
        return NODE_LOAD_MEMORY.equals(node)
                || NODE_INTENT_ROUTER.equals(node)
                || NODE_GENERAL_CHAT.equals(node);
    }

    private WorkflowStreamEvent toFileChanged(WorkflowStreamEvent event) {
        Map<String, Object> payload = event.payload();
        if (payload == null || !"executed".equals(String.valueOf(payload.get("phase")))) {
            return null;
        }
        String toolName = String.valueOf(payload.getOrDefault("name", ""));
        String action = resolveFileAction(toolName, payload.get("result"));
        if (action == null) {
            return null;
        }
        if (!isSuccessfulFileMutation(payload.get("result"))) {
            return null;
        }
        Map<String, Object> arguments = parseArguments(payload.get("arguments"));
        String path = objectToString(arguments.get("relativeFilePath"));
        if (StrUtil.isBlank(path)) {
            return null;
        }
        Map<String, Object> clientPayload = new LinkedHashMap<>();
        clientPayload.put("action", action);
        clientPayload.put("path", path);
        return clientBuilder(event, FILE_CHANGED)
                .displayText(path)
                .payload(clientPayload)
                .build();
    }

    private WorkflowStreamEvent toError(WorkflowStreamEvent event) {
        String message = event.payload() == null
                ? event.displayText()
                : objectToString(event.payload().get("message"));
        message = StrUtil.blankToDefault(StrUtil.trim(message), "生成过程中出现未知错误。");
        return clientBuilder(event, ERROR)
                .displayText(message)
                .payload(Map.of("message", message))
                .build();
    }

    private WorkflowStreamEvent.WorkflowStreamEventBuilder clientBuilder(WorkflowStreamEvent event, String eventType) {
        return WorkflowStreamEvent.builder()
                .eventId(newEventId())
                .eventType(eventType)
                .appId(event.appId())
                .codeGenType(event.codeGenType())
                .node(event.node())
                .stepNo(event.stepNo())
                .timestamp(event.timestamp())
                .persistable(false);
    }

    private String resolveStepTitle(WorkflowStreamEvent event) {
        if (event.payload() != null) {
            Object title = event.payload().get("title");
            if (title == null) {
                title = event.payload().get("message");
            }
            if (title != null && StrUtil.isNotBlank(String.valueOf(title))) {
                return cleanStepTitle(String.valueOf(title));
            }
        }
        return cleanStepTitle(event.displayText());
    }

    private String cleanStepTitle(String text) {
        if (StrUtil.isBlank(text)) {
            return "";
        }
        return text
                .replaceAll("(?i)STEP\\s*\\d+", "")
                .replace("###", "")
                .replace("：", " ")
                .replace(":", " ")
                .replace("\n", " ")
                .replaceAll("\\s+", " ")
                .trim();
    }

    private String resolveFileAction(String toolName) {
        return switch (toolName) {
            case "writeFile" -> null;
            case "modifyFile" -> "modify";
            case "deleteFile" -> "delete";
            default -> null;
        };
    }

    private String resolveFileAction(String toolName, Object rawResult) {
        if (!"writeFile".equals(toolName)) {
            return resolveFileAction(toolName);
        }
        String result = objectToString(rawResult);
        if (StrUtil.contains(result, "新建文件")) {
            return "create";
        }
        return "write";
    }

    private boolean isSuccessfulFileMutation(Object rawResult) {
        String result = objectToString(rawResult);
        if (StrUtil.isBlank(result)) {
            return false;
        }
        return result.contains("文件写入成功")
                || result.contains("文件修改成功")
                || result.contains("文件删除成功");
    }

    private Map<String, Object> parseArguments(Object rawArguments) {
        if (rawArguments instanceof Map<?, ?> map) {
            Map<String, Object> result = new LinkedHashMap<>();
            map.forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        }
        if (!(rawArguments instanceof String text) || StrUtil.isBlank(text)) {
            return Map.of();
        }
        try {
            Map<String, Object> result = new LinkedHashMap<>();
            JSONUtil.parseObj(text).forEach((key, value) -> result.put(String.valueOf(key), value));
            return result;
        } catch (Exception ignored) {
            return Map.of();
        }
    }

    private String newEventId() {
        return UUID.randomUUID().toString();
    }

    private String objectToString(Object value) {
        return value == null ? null : String.valueOf(value);
    }
}
