package io.github.sceneryj.lingforgeai.service.impl;

import io.github.sceneryj.lingforgeai.workflow.ClientWorkflowEventMapper;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Map;

class GenerationHistoryMarkdownBuilderTest {

    private final ClientWorkflowEventMapper mapper = new ClientWorkflowEventMapper();

    @Test
    void shouldOnlyPersistClientVisibleMarkdown() throws Exception {
        Object builder = newHistoryBuilder("个人博客", "创建一个现代化的个人博客");
        WorkflowStreamEvent internalStep = WorkflowStreamEvent.step(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "分析用户需求",
                Map.of(
                        "title", "分析用户需求",
                        "summary", "这段内部 summary 不应该直接进入历史"
                )
        );
        WorkflowStreamEvent internalToken = WorkflowStreamEvent.text(
                "react_agent_generate",
                "这段内部模型 token 不应该进入历史"
        );
        WorkflowStreamEvent internalDetail = WorkflowStreamEvent.stepDetail(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "## 需求理解\n\n需要文章列表和详情页。"
        );

        appendClientEvent(builder, internalStep);
        appendClientEvent(builder, internalToken);
        appendClientEvent(builder, internalDetail);

        String markdown = buildSuccessMessage(builder);

        Assertions.assertTrue(markdown.contains("### STEP 3: 分析用户需求"));
        Assertions.assertTrue(markdown.contains("## 需求理解"));
        Assertions.assertFalse(markdown.contains("这段内部 summary 不应该直接进入历史"));
        Assertions.assertFalse(markdown.contains("这段内部模型 token 不应该进入历史"));
    }

    @Test
    void shouldMergeTokenLevelStepDetailBeforePersisting() throws Exception {
        Object builder = newHistoryBuilder("登录页", "使用 vue 生成一个科技感炫酷的登录页面");
        appendClientEvent(builder, WorkflowStreamEvent.step(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "分析用户需求",
                Map.of("title", "分析用户需求")
        ));

        for (String token : new String[]{"好的", "，", "作为", "资深", "产品", "需求", "分析师", "。\n\n", "##", " ", "需求", "理解"}) {
            appendClientEvent(builder, WorkflowStreamEvent.stepDetail(
                    1L,
                    "vue_project",
                    "requirements_analysis",
                    3,
                    token
            ));
        }

        String markdown = buildSuccessMessage(builder);

        Assertions.assertTrue(markdown.contains("好的，作为资深产品需求分析师。"));
        Assertions.assertTrue(markdown.contains("## 需求理解"));
        Assertions.assertFalse(markdown.contains("好的\n\n，\n\n作为"));
        Assertions.assertFalse(markdown.contains("产品\n\n需求\n\n分析师"));
    }

    @Test
    void shouldPreserveMarkdownStructureWhenTokensSplitBoundaries() throws Exception {
        Object builder = newHistoryBuilder("登录页", "使用 vue 生成一个科技感炫酷的登录页面");
        appendClientEvent(builder, WorkflowStreamEvent.step(
                1L,
                "vue_project",
                "requirements_analysis",
                3,
                "分析用户需求",
                Map.of("title", "分析用户需求")
        ));

        for (String token : new String[]{
                "##", "需求", "理解", "用户", "核心", "需求", "是", "登录", "页", "。\n",
                "-", "实现", "深色", "背景", "。\n",
                "- ", "**", "功能", "点", "1", "：", "科技", "感", "**"
        }) {
            appendClientEvent(builder, WorkflowStreamEvent.stepDetail(
                    1L,
                    "vue_project",
                    "requirements_analysis",
                    3,
                    token
            ));
        }

        String markdown = buildSuccessMessage(builder);

        Assertions.assertTrue(markdown.contains("## 需求理解\n\n用户核心需求是登录页。"));
        Assertions.assertTrue(markdown.contains("- 实现深色背景。"));
        Assertions.assertTrue(markdown.contains("- **功能点1：科技感**"));
        Assertions.assertFalse(markdown.contains("## 需求理解用户"));
        Assertions.assertFalse(markdown.contains("-实现"));
    }

    @Test
    void generalChatShouldPersistOnlyAssistantAnswer() throws Exception {
        Object builder = newHistoryBuilder("使用", "你是什么模型？");

        for (String token : new String[]{"## 标题", "\n\n", "| A | B |", "\n", "| --- | --- |", "\n", "| 1 | 2 |"}) {
            appendClientEvent(builder, WorkflowStreamEvent.text("general_chat", token)
                    .withRuntimeDefaults(1L, "html", "general_chat"));
        }

        String markdown = buildSuccessMessage(builder);

        Assertions.assertEquals("""
                ## 标题

                | A | B |
                | --- | --- |
                | 1 | 2 |""", markdown);
    }

    private Object newHistoryBuilder(String appName, String userMessage) throws Exception {
        Class<?> builderClass = Class.forName(AppServiceImpl.class.getName() + "$GenerationHistoryMarkdownBuilder");
        Constructor<?> constructor = builderClass.getDeclaredConstructor(String.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(appName, userMessage);
    }

    private void appendClientEvent(Object builder, WorkflowStreamEvent internalEvent) throws Exception {
        WorkflowStreamEvent clientEvent = mapper.toClientEvent(internalEvent, false);
        if (clientEvent != null) {
            Method append = builder.getClass().getDeclaredMethod("append", WorkflowStreamEvent.class);
            append.setAccessible(true);
            append.invoke(builder, clientEvent);
        }
    }

    private String buildSuccessMessage(Object builder) throws Exception {
        Method buildSuccessMessage = builder.getClass().getDeclaredMethod("buildSuccessMessage");
        buildSuccessMessage.setAccessible(true);
        return (String) buildSuccessMessage.invoke(builder);
    }
}
