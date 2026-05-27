package io.github.sceneryj.lingforgeai.ai.tools;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;

import java.util.List;

class ToolDisplayServiceTest {

    private final ToolDisplayService toolDisplayService = new ToolDisplayService(List.of(new FileWriteTool(null)));

    @Test
    void formatToolRequest() {
        var toolCall = new AssistantMessage.ToolCall("1", "function", ToolNames.WRITE_FILE, "{}");
        String result = toolDisplayService.formatToolRequest(toolCall);
        Assertions.assertTrue(result.contains("[选择工具] 写入文件"));
    }

    @Test
    void formatWriteFileResponse() {
        var toolResponse = new ToolResponseMessage.ToolResponse("1", ToolNames.WRITE_FILE, "ok");
        String arguments = """
                {"relativeFilePath":"src/App.vue","content":"<template>Hi</template>"}
                """;
        String result = toolDisplayService.formatToolResponse(toolResponse, arguments);
        Assertions.assertTrue(result.contains("[工具调用] 写入文件 src/App.vue"));
        Assertions.assertTrue(result.contains("内容长度"));
    }

    @Test
    void unknownToolResponseShouldNotDisplay() {
        var toolResponse = new ToolResponseMessage.ToolResponse("1", "read_skill", "skill content");
        String result = toolDisplayService.formatToolResponse(toolResponse, "{}");
        Assertions.assertEquals("", result);
        Assertions.assertFalse(toolDisplayService.isDisplayableTool("read_skill"));
    }

    @Test
    void nonDisplayableProjectToolShouldNotDisplay() {
        ToolDisplayService service = new ToolDisplayService(List.of(new FileReadRangeTool(null)));
        Assertions.assertFalse(service.isDisplayableTool(ToolNames.READ_FILE_RANGE));
    }
}
