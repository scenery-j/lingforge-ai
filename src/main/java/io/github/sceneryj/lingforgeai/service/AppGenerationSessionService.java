package io.github.sceneryj.lingforgeai.service;

import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import reactor.core.publisher.Flux;

/**
 * 应用生成会话服务。
 *
 * <p>这是后端的运行中会话复用机制，不是前端防抖或展示层兜底。
 * 同一个应用同一时间只能有一个真实生成流程。刷新页面、重新进入项目或打开多个标签页时，
 * 新连接只能订阅现有会话，不能重新启动工作流。</p>
 */
public interface AppGenerationSessionService {

    Flux<WorkflowStreamEvent> subscribeOrStart(Long appId,
                                               String message,
                                               CodeGenTypeEnum codeGenType,
                                               Flux<WorkflowStreamEvent> source);

    boolean isRunning(Long appId);
}
