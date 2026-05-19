package com.yupi.yuaicodemother.workflow;

import com.alibaba.cloud.ai.graph.CompiledGraph;
import com.alibaba.cloud.ai.graph.StateGraph;
import com.alibaba.cloud.ai.graph.exception.GraphStateException;
import com.yupi.yuaicodemother.ai.AiCodeGenTypeRoutingService;
import com.yupi.yuaicodemother.core.AiCodeGeneratorFacade;
import com.yupi.yuaicodemother.core.builder.VueProjectBuilder;
import com.yupi.yuaicodemother.exception.BusinessException;
import com.yupi.yuaicodemother.exception.ErrorCode;
import com.yupi.yuaicodemother.workflow.node.CodeQualityCheckNode;
import com.yupi.yuaicodemother.workflow.node.ContentImageCollectorNode;
import com.yupi.yuaicodemother.workflow.node.DiagramCollectorNode;
import com.yupi.yuaicodemother.workflow.node.IllustrationCollectorNode;
import com.yupi.yuaicodemother.workflow.node.ImageAggregatorNode;
import com.yupi.yuaicodemother.workflow.node.ImagePlanNode;
import com.yupi.yuaicodemother.workflow.node.LogoCollectorNode;
import com.yupi.yuaicodemother.workflow.node.PromptEnhancerNode;
import com.yupi.yuaicodemother.workflow.node.ReactAgentCodeGenerateNode;
import com.yupi.yuaicodemother.workflow.node.RouteCodeGenTypeNode;
import com.yupi.yuaicodemother.workflow.node.VueProjectBuildNode;
import com.yupi.yuaicodemother.workflow.service.CodeQualityService;
import com.yupi.yuaicodemother.workflow.service.ImagePlanningService;
import com.yupi.yuaicodemother.workflow.service.ImageResourceCollector;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;

import static com.alibaba.cloud.ai.graph.StateGraph.END;
import static com.alibaba.cloud.ai.graph.StateGraph.START;
import static com.alibaba.cloud.ai.graph.action.AsyncEdgeAction.edge_async;
import static com.alibaba.cloud.ai.graph.action.AsyncNodeAction.node_async;

/**
 * Spring AI Alibaba Graph 代码生成工作流工厂。
 */
@Slf4j
@Component
public class CodeGenWorkflowFactory {

    private final CompiledGraph compiledGraph;

    public CodeGenWorkflowFactory(ImagePlanningService imagePlanningService,
                                  ImageResourceCollector imageResourceCollector,
                                  AiCodeGenTypeRoutingService routingService,
                                  AiCodeGeneratorFacade aiCodeGeneratorFacade,
                                  CodeQualityService codeQualityService,
                                  VueProjectBuilder vueProjectBuilder) {
        this.compiledGraph = createCompiledGraph(
                imagePlanningService,
                imageResourceCollector,
                routingService,
                aiCodeGeneratorFacade,
                codeQualityService,
                vueProjectBuilder);
    }

    public CompiledGraph compiledGraph() {
        return compiledGraph;
    }

    private CompiledGraph createCompiledGraph(ImagePlanningService imagePlanningService,
                                              ImageResourceCollector imageResourceCollector,
                                              AiCodeGenTypeRoutingService routingService,
                                              AiCodeGeneratorFacade aiCodeGeneratorFacade,
                                              CodeQualityService codeQualityService,
                                              VueProjectBuilder vueProjectBuilder) {
        try {
            StateGraph graph = new StateGraph("codegen_graph_workflow", CodeGenWorkflowState.keyStrategyFactory())
                    .addNode("image_plan", node_async(new ImagePlanNode(imagePlanningService)))
                    .addNode("content_image_collector", node_async(new ContentImageCollectorNode(imageResourceCollector)))
                    .addNode("illustration_collector", node_async(new IllustrationCollectorNode(imageResourceCollector)))
                    .addNode("diagram_collector", node_async(new DiagramCollectorNode(imageResourceCollector)))
                    .addNode("logo_collector", node_async(new LogoCollectorNode(imageResourceCollector)))
                    .addNode("image_aggregator", node_async(new ImageAggregatorNode()))
                    .addNode("prompt_enhancer", node_async(new PromptEnhancerNode()))
                    .addNode("router", node_async(new RouteCodeGenTypeNode(routingService)))
                    .addNode("code_generator", node_async(new ReactAgentCodeGenerateNode(aiCodeGeneratorFacade)))
                    .addNode("code_quality_check", node_async(new CodeQualityCheckNode(codeQualityService)))
                    .addNode("vue_project_builder", node_async(new VueProjectBuildNode(vueProjectBuilder)))
                    .addEdge(START, "image_plan")
                    .addEdge("image_plan", "content_image_collector")
                    .addEdge("image_plan", "illustration_collector")
                    .addEdge("image_plan", "diagram_collector")
                    .addEdge("image_plan", "logo_collector")
                    .addEdge("content_image_collector", "image_aggregator")
                    .addEdge("illustration_collector", "image_aggregator")
                    .addEdge("diagram_collector", "image_aggregator")
                    .addEdge("logo_collector", "image_aggregator")
                    .addEdge("image_aggregator", "prompt_enhancer")
                    .addEdge("prompt_enhancer", "router")
                    .addEdge("router", "code_generator")
                    .addEdge("code_generator", "code_quality_check")
                    .addConditionalEdges("code_quality_check",
                            edge_async(new QualityRoute()),
                            Map.of(
                                    "retry", "code_generator",
                                    "build", "vue_project_builder",
                                    "skip_build", END,
                                    "finish", END
                            ))
                    .addConditionalEdges("vue_project_builder",
                            edge_async(new QualityRoute()),
                            Map.of(
                                    "retry", "code_generator",
                                    "build", END,
                                    "skip_build", END,
                                    "finish", END
                            ));
            CompiledGraph compiled = graph.compile();
            log.info("Spring AI Alibaba Graph 工作流编译完成\n{}",
                    compiled.getGraph(com.alibaba.cloud.ai.graph.GraphRepresentation.Type.MERMAID).content());
            return compiled;
        } catch (GraphStateException e) {
            throw new BusinessException(ErrorCode.SYSTEM_ERROR, "代码生成工作流创建失败：" + e.getMessage());
        }
    }
}
