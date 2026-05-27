package io.github.sceneryj.lingforgeai.core.generator.adapter;

import com.alibaba.cloud.ai.graph.OverAllState;
import com.alibaba.cloud.ai.graph.streaming.StreamingOutput;
import io.github.sceneryj.lingforgeai.ai.tools.FileWriteTool;
import io.github.sceneryj.lingforgeai.ai.tools.ToolDisplayService;
import io.github.sceneryj.lingforgeai.ai.tools.ToolNames;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.ToolResponseMessage;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

class VueAgentStreamAdapterTest {

    private final VueAgentStreamAdapter adapter = new VueAgentStreamAdapter(
            new ToolDisplayService(List.of(new FileWriteTool(null))));

    @Test
    void adaptStreamingTextAndToolMessages() {
        var state = new OverAllState(Map.of());
        var text = new StreamingOutput<>(new AssistantMessage("开始生成"), "agent", "node", state);
        var toolCall = new AssistantMessage.ToolCall("call-1", "function", ToolNames.WRITE_FILE,
                "{\"relativeFilePath\":\"src/App.vue\",\"content\":\"hello\"}");
        var assistant = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(toolCall))
                .build();
        var toolResponse = ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse("call-1", ToolNames.WRITE_FILE, "ok")))
                .build();

        List<String> chunks = adapter.adapt(Flux.just(
                text,
                new StreamingOutput<>(assistant, "agent", "node", state),
                new StreamingOutput<>(toolResponse, "agent", "node", state)
        )).collectList().block();

        Assertions.assertNotNull(chunks);
        Assertions.assertTrue(String.join("", chunks).contains("开始生成"));
        Assertions.assertTrue(String.join("", chunks).contains("[工具调用] 写入文件 src/App.vue"));
    }

    @Test
    void adaptShouldHideInternalSkillToolMessages() {
        var skillToolCall = new AssistantMessage.ToolCall("skill-call-1", "function", "read_skill",
                "{\"skill\":\"ui-ux-pro-max\"}");
        var assistant = AssistantMessage.builder()
                .content("")
                .toolCalls(List.of(skillToolCall))
                .build();
        var toolResponse = ToolResponseMessage.builder()
                .responses(List.of(new ToolResponseMessage.ToolResponse("skill-call-1", "read_skill", "large skill content")))
                .build();
        var state = new OverAllState(Map.of());

        List<String> chunks = adapter.adapt(Flux.just(
                new StreamingOutput<>(assistant, "agent", "node", state),
                new StreamingOutput<>(toolResponse, "agent", "node", state)
        )).collectList().block();

        Assertions.assertNotNull(chunks);
        Assertions.assertTrue(chunks.isEmpty());
    }
}
