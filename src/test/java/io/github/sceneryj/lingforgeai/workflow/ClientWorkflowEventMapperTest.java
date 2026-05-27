package io.github.sceneryj.lingforgeai.workflow;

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

    @Test
    void codeGenerationStreamTextShouldExposeMessageDelta() {
        WorkflowStreamEvent event = WorkflowStreamEvent.text(
                "react_agent_generate",
                "正在读取 LoginPage.vue 并定位选中的标题文本。"
        ).withRuntimeDefaults(1L, "vue_project", "react_agent_generate");

        WorkflowStreamEvent clientEvent = mapper.toClientEvent(event, false);

        Assertions.assertNotNull(clientEvent);
        Assertions.assertEquals(ClientWorkflowEventMapper.MESSAGE_DELTA, clientEvent.eventType());
        Assertions.assertEquals("正在读取 LoginPage.vue 并定位选中的标题文本。", clientEvent.displayText());
    }

    @Test
    void compactModeShouldStillExposeStepDetailForVisualEditProgress() {
        WorkflowStreamEvent event = WorkflowStreamEvent.stepDetail(
                1L,
                "vue_project",
                "requirements_analysis",
                2,
                "正在分析选中元素和影响范围。"
        );

        WorkflowStreamEvent clientEvent = mapper.toClientEvent(event, true);

        Assertions.assertNotNull(clientEvent);
        Assertions.assertEquals(ClientWorkflowEventMapper.STEP_DETAIL, clientEvent.eventType());
        Assertions.assertEquals("正在分析选中元素和影响范围。", clientEvent.displayText());
    }

    @Test
    void generalChatShouldHideInternalWorkflowStepsButExposeAnswerText() {
        Assertions.assertNull(mapper.toClientEvent(WorkflowStreamEvent.step(
                1L,
                "html",
                "load_memory",
                1,
                "加载项目上下文",
                Map.of()
        ), false));
        Assertions.assertNull(mapper.toClientEvent(WorkflowStreamEvent.stepDetail(
                1L,
                "html",
                "intent_router",
                2,
                "判定本轮意图为 general_chat，将作为普通对话回复。"
        ), false));
        Assertions.assertNull(mapper.toClientEvent(WorkflowStreamEvent.step(
                1L,
                "html",
                "general_chat",
                3,
                "对话回复",
                Map.of("intent", "general_chat")
        ), false));

        WorkflowStreamEvent answer = mapper.toClientEvent(
                WorkflowStreamEvent.text("general_chat", "我是 Codex。")
                        .withRuntimeDefaults(1L, "html", "general_chat"),
                false
        );

        Assertions.assertNotNull(answer);
        Assertions.assertEquals(ClientWorkflowEventMapper.MESSAGE_DELTA, answer.eventType());
        Assertions.assertEquals("我是 Codex。", answer.displayText());
    }

    @Test
    void generalChatShouldExposeMarkdownStructuralTokens() {
        for (String token : new String[]{"\n", "|", "---"}) {
            WorkflowStreamEvent clientEvent = mapper.toClientEvent(
                    WorkflowStreamEvent.text("general_chat", token)
                            .withRuntimeDefaults(1L, "html", "general_chat"),
                    false
            );

            Assertions.assertNotNull(clientEvent);
            Assertions.assertEquals(ClientWorkflowEventMapper.MESSAGE_DELTA, clientEvent.eventType());
            Assertions.assertEquals(token, clientEvent.displayText());
        }
    }
}
