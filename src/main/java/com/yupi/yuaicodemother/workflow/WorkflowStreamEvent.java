package com.yupi.yuaicodemother.workflow;

import cn.hutool.core.util.StrUtil;
import lombok.Builder;

import java.io.Serializable;
import java.util.Map;

/**
 * Graph 工作流对外输出的内部事件。
 *
 * <p>节点只描述发生了什么，Runner 再统一决定如何转成 SSE、是否持久化、如何展示。</p>
 */
@Builder
public record WorkflowStreamEvent(
        String eventType,
        Long appId,
        String codeGenType,
        String node,
        Integer stepNo,
        String displayText,
        Map<String, Object> payload,
        boolean persistable
) implements Serializable {

    public static WorkflowStreamEvent step(Long appId,
                                           String codeGenType,
                                           String node,
                                           Integer stepNo,
                                           String title,
                                           Map<String, Object> payload) {
        String displayText = StrUtil.format("\n\n### STEP {}：{}\n\n", stepNo, title);
        return WorkflowStreamEvent.builder()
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
        return WorkflowStreamEvent.builder()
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

    public static WorkflowStreamEvent text(String node, String displayText) {
        return WorkflowStreamEvent.builder()
                .eventType("stream_text")
                .node(node)
                .displayText(displayText)
                .persistable(false)
                .build();
    }

    public static WorkflowStreamEvent error(Long appId, String codeGenType, String message) {
        return WorkflowStreamEvent.builder()
                .eventType("app_error")
                .appId(appId)
                .codeGenType(codeGenType)
                .displayText("\n\n[生成失败] " + message + "\n\n")
                .payload(Map.of("message", StrUtil.blankToDefault(message, "未知错误")))
                .persistable(true)
                .build();
    }
}
