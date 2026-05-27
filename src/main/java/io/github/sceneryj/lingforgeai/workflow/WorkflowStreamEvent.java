package io.github.sceneryj.lingforgeai.workflow;

import cn.hutool.core.util.StrUtil;
import lombok.Builder;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Graph 工作流对外输出的内部事件。
 *
 * <p>节点只描述发生了什么，Runner 再统一决定如何转成 SSE、是否持久化、如何展示。</p>
 */
@Builder
public record WorkflowStreamEvent(
        String eventId,
        String eventType,
        Long appId,
        String codeGenType,
        String node,
        Integer stepNo,
        String displayText,
        Map<String, Object> payload,
        Long timestamp,
        boolean persistable
) implements Serializable {

    public static WorkflowStreamEvent step(Long appId,
                                           String codeGenType,
                                           String node,
                                           Integer stepNo,
                                           String title,
                                           Map<String, Object> payload) {
        String displayText = StrUtil.format("\n\n### STEP {}：{}\n\n", stepNo, title);
        return builderWithDefaults("chat_step")
                .eventType("chat_step")
                .appId(appId)
                .codeGenType(codeGenType)
                .node(node)
                .stepNo(stepNo)
                .displayText(displayText)
                .payload(payload)
                .persistable(true)
                .build();
    }

    public static WorkflowStreamEvent buildStatus(Long appId,
                                                  String codeGenType,
                                                  String node,
                                                  Integer stepNo,
                                                  String displayText,
                                                  Map<String, Object> payload) {
        return builderWithDefaults("build_status")
                .eventType("build_status")
                .appId(appId)
                .codeGenType(codeGenType)
                .node(node)
                .stepNo(stepNo)
                .displayText(displayText)
                .payload(payload)
                .persistable(true)
                .build();
    }

    public static WorkflowStreamEvent stepDetail(Long appId,
                                                 String codeGenType,
                                                 String node,
                                                 Integer stepNo,
                                                 String displayText) {
        return builderWithDefaults("step_detail")
                .eventType("step_detail")
                .appId(appId)
                .codeGenType(codeGenType)
                .node(node)
                .stepNo(stepNo)
                .displayText(StrUtil.nullToDefault(displayText, ""))
                .payload(Map.of())
                .persistable(true)
                .build();
    }

    public static WorkflowStreamEvent text(String node, String displayText) {
        return builderWithDefaults("stream_text")
                .eventType("stream_text")
                .node(node)
                .displayText(displayText)
                .payload(Map.of())
                .persistable(false)
                .build();
    }

    public static WorkflowStreamEvent fileOperation(Long appId,
                                                    String codeGenType,
                                                    String node,
                                                    String displayText,
                                                    Map<String, Object> payload) {
        return fileOperation(appId, codeGenType, node, displayText, payload, true);
    }

    public static WorkflowStreamEvent fileOperation(Long appId,
                                                    String codeGenType,
                                                    String node,
                                                    String displayText,
                                                    Map<String, Object> payload,
                                                    boolean persistable) {
        return builderWithDefaults("file_operation")
                .eventType("file_operation")
                .appId(appId)
                .codeGenType(codeGenType)
                .node(node)
                .displayText(displayText)
                .payload(payload)
                .persistable(persistable)
                .build();
    }

    public static WorkflowStreamEvent error(Long appId, String codeGenType, String message) {
        return builderWithDefaults("app_error")
                .eventType("app_error")
                .appId(appId)
                .codeGenType(codeGenType)
                .displayText("\n\n[生成失败] " + message + "\n\n")
                .payload(Map.of("message", StrUtil.blankToDefault(message, "未知错误")))
                .persistable(true)
                .build();
    }

    public static WorkflowStreamEvent warning(Long appId,
                                              String codeGenType,
                                              String node,
                                              Integer stepNo,
                                              String message,
                                              Map<String, Object> payload) {
        return builderWithDefaults("generation_warning")
                .eventType("generation_warning")
                .appId(appId)
                .codeGenType(codeGenType)
                .node(node)
                .stepNo(stepNo)
                .displayText("\n\n[生成告警] " + StrUtil.blankToDefault(message, "生成过程异常，继续检查已生成文件") + "\n\n")
                .payload(payload == null ? Map.of() : payload)
                .persistable(true)
                .build();
    }

    public static WorkflowStreamEvent done(Long appId, String codeGenType) {
        return builderWithDefaults("generation_done")
                .eventType("generation_done")
                .appId(appId)
                .codeGenType(codeGenType)
                .displayText("\n\n生成流程已完成。\n\n")
                .payload(Map.of("success", true))
                .persistable(true)
                .build();
    }

    public WorkflowStreamEvent withRuntimeDefaults(Long fallbackAppId, String fallbackCodeGenType, String fallbackNode) {
        return WorkflowStreamEvent.builder()
                .eventId(StrUtil.blankToDefault(eventId, UUID.randomUUID().toString()))
                .eventType(StrUtil.blankToDefault(eventType, "stream_text"))
                .appId(appId == null ? fallbackAppId : appId)
                .codeGenType(StrUtil.blankToDefault(codeGenType, fallbackCodeGenType))
                .node(StrUtil.blankToDefault(node, fallbackNode))
                .stepNo(stepNo)
                .displayText(StrUtil.nullToDefault(displayText, ""))
                .payload(payload == null ? Map.of() : payload)
                .timestamp(timestamp == null ? Instant.now().toEpochMilli() : timestamp)
                .persistable(persistable)
                .build();
    }

    private static WorkflowStreamEventBuilder builderWithDefaults(String eventType) {
        return WorkflowStreamEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .eventType(eventType)
                .payload(Map.of())
                .timestamp(Instant.now().toEpochMilli());
    }
}
