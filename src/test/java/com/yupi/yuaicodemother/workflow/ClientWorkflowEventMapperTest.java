package com.yupi.yuaicodemother.workflow;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

class ClientWorkflowEventMapperTest {

    private final ClientWorkflowEventMapper mapper = new ClientWorkflowEventMapper();

    @Test
    void createWriteFileEventShouldMarkActionAsCreateWhenToolResultIsNewFile() {
        WorkflowStreamEvent event = WorkflowStreamEvent.fileOperation(
                1L,
                "vue_project",
                "agent",
                "write file",
                Map.of(
                        "phase", "executed",
                        "name", "writeFile",
                        "arguments", "{\"relativeFilePath\":\"src/components/CyberButton.vue\"}",
                        "result", "文件写入成功（新建文件）: src/components/CyberButton.vue"
                )
        );

        WorkflowStreamEvent clientEvent = mapper.toClientEvent(event, false);

        Assertions.assertNotNull(clientEvent);
        Assertions.assertEquals(ClientWorkflowEventMapper.FILE_CHANGED, clientEvent.eventType());
        Assertions.assertEquals("create", clientEvent.payload().get("action"));
        Assertions.assertEquals("src/components/CyberButton.vue", clientEvent.payload().get("path"));
    }

    @Test
    void stepEventShouldOnlyExposeTitleAndStepNo() {
        WorkflowStreamEvent event = WorkflowStreamEvent.step(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "分析用户需求",
                Map.of(
                        "title", "分析用户需求",
                        "summary", "需求聚焦在科技感登录页，需要包含账号输入、密码输入和登录按钮。"
                )
        );

        WorkflowStreamEvent clientEvent = mapper.toClientEvent(event, false);

        Assertions.assertNotNull(clientEvent);
        Assertions.assertEquals(ClientWorkflowEventMapper.STEP, clientEvent.eventType());
        Assertions.assertEquals("分析用户需求", clientEvent.payload().get("title"));
        Assertions.assertFalse(clientEvent.payload().containsKey("summary"));
    }

    @Test
    void stepDetailEventShouldExposeMarkdownChunk() {
        WorkflowStreamEvent event = WorkflowStreamEvent.stepDetail(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "## 需求理解\n需要一个科技感登录页。"
        );

        WorkflowStreamEvent clientEvent = mapper.toClientEvent(event, false);

        Assertions.assertNotNull(clientEvent);
        Assertions.assertEquals(ClientWorkflowEventMapper.STEP_DETAIL, clientEvent.eventType());
        Assertions.assertEquals(3, clientEvent.payload().get("stepNo"));
        Assertions.assertEquals("## 需求理解\n需要一个科技感登录页。", clientEvent.displayText());
    }
}
