package io.github.sceneryj.lingforgeai.workflow;

import com.alibaba.cloud.ai.graph.CompileConfig;
import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.checkpoint.config.SaverConfig;
import com.alibaba.cloud.ai.graph.checkpoint.savers.redis.RedisSaver;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.alibaba.cloud.ai.graph.action.AsyncNodeActionWithConfig;
import io.github.sceneryj.lingforgeai.core.AiCodeGeneratorFacade;
import io.github.sceneryj.lingforgeai.core.builder.VueProjectBuilder;
import io.github.sceneryj.lingforgeai.exception.BusinessException;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.workflow.node.*;
import io.github.sceneryj.lingforgeai.workflow.service.CodeQualityService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.stereotype.Component;

import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncEdgeAction.edge_async;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

/**
 * 统一聊天代码生成 Graph 工作流工厂。
 *
 * <pre>
 * Graph 结构（Mermaid）：
 * START
 *   → load_memory（加载长短期记忆）
 *   → intent_router（意图分流）
 *       → general_chat → save_memory → END
 *       → code_generation:
 *           → requirements_analysis（需求分析）
 *           → plan_design（方案规划）
 *           → code_generator（ReactAgent 生成）
 *           → code_quality_check（质量评审）
 *               → pass → build_project → save_memory → END
 *               → fail → retry → code_generator（最多 2 次）
 *   → save_memory → END
 * </pre>
 */
@Slf4j
@Component
public class CodeGenWorkflowFactory {

    private final CompiledGraph compiledGraph;

    public CodeGenWorkflowFactory(ChatModel chatModel,
                                  AiCodeGeneratorFacade aiCodeGeneratorFacade,
                                  CodeQualityService codeQualityService,
                                  VueProjectBuilder vueProjectBuilder,
                                  RedisSaver redisSaver) {
        this.compiledGraph = createCompiledGraph(
                chatModel, aiCodeGeneratorFacade, codeQualityService,
                vueProjectBuilder, redisSaver);
    }

    public CompiledGraph compiledGraph() {
        return compiledGraph;
    }

    private CompiledGraph createCompiledGraph(ChatModel chatModel,
                                              AiCodeGeneratorFacade aiCodeGeneratorFacade,
                                              CodeQualityService codeQualityService,
                                              VueProjectBuilder vueProjectBuilder,
                                              RedisSaver redisSaver) {
        try {
            StateGraph graph = new StateGraph("app_chat_workflow", CodeGenWorkflowState.keyStrategyFactory())
                    // ── 记忆加载 ──
                    .addNode("load_memory", AsyncNodeActionWithConfig.node_async(new LoadMemoryNode()))
                    // ── 意图路由 ──
                    .addNode("intent_router", node_async(new IntentRouterNode(chatModel)))
                    // ── 普通对话 ──
                    .addNode("general_chat", node_async(new GeneralChatNode(chatModel)))
                    // ── 代码生成链路 ──
                    .addNode("requirements_analysis", node_async(new RequirementsAnalysisNode(chatModel)))
                    .addNode("plan_design", node_async(new PlanDesignNode(chatModel)))
                    .addNode("code_generator", node_async(new ReactAgentCodeGenerateNode(aiCodeGeneratorFacade)))
                    .addNode("code_quality_check", node_async(new CodeQualityCheckNode(codeQualityService)))
                    .addNode("build_project", node_async(new VueProjectBuildNode(vueProjectBuilder)))
                    // ── 记忆保存 ──
                    .addNode("save_memory", AsyncNodeActionWithConfig.node_async(new SaveMemoryNode(chatModel)))

                    // ── 边 ──
                    .addEdge(START, "load_memory")
                    .addEdge("load_memory", "intent_router")
                    // 意图分流
                    .addConditionalEdges("intent_router",
                            edge_async(new IntentRoute()),
                            Map.of(
                                    "general_chat", "general_chat",
                                    "code_generation", "requirements_analysis"
                            ))
                    // 普通对话直接到记忆保存
                    .addEdge("general_chat", "save_memory")
                    // 代码生成链路
                    .addEdge("requirements_analysis", "plan_design")
                    .addEdge("plan_design", "code_generator")
                    .addEdge("code_generator", "code_quality_check")
                    // 质量检查后条件路由
                    .addConditionalEdges("code_quality_check",
                            edge_async(new QualityRoute()),
                            Map.of(
                                    "retry", "code_generator",
                                    "build", "build_project",
                                    "skip_build", "save_memory",
                                    "finish", "save_memory"
                            ))
                    // 构建后条件路由
                    .addConditionalEdges("build_project",
                            edge_async(new QualityRoute()),
                            Map.of(
                                    "retry", "code_generator",
                                    "build", "save_memory",
                                    "skip_build", "save_memory",
                                    "finish", "save_memory"
                            ))
                    // 记忆保存后结束
                    .addEdge("save_memory", END);

            SaverConfig saverConfig = SaverConfig.builder()
                    .register(redisSaver)
                    .build();
            CompileConfig compileConfig = CompileConfig.builder()
                    .saverConfig(saverConfig)
                    .build();
            CompiledGraph compiled = graph.compile(compileConfig);
            log.info("统一聊天 Graph 工作流编译完成\n{}",
                    compiled.getGraph(com.alibaba.cloud.ai.graph.GraphRepresentation.Type.MERMAID).content());
            return compiled;
        } catch (GraphStateException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "工作流创建失败：" + e.getMessage());
        }
    }
}
