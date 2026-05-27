package io.github.sceneryj.lingforgeai.controller;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import io.github.sceneryj.lingforgeai.annotation.AuthCheck;
import io.github.sceneryj.lingforgeai.constant.UserConstant;
import io.github.sceneryj.lingforgeai.exception.ErrorCode;
import io.github.sceneryj.lingforgeai.exception.ThrowUtils;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import io.github.sceneryj.lingforgeai.service.AppService;
import io.github.sceneryj.lingforgeai.workflow.CodeGenWorkflowRunner;
import jakarta.annotation.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

import java.util.Map;

/**
 * 工作流调试接口。
 */
@RestController
@RequestMapping("/workflow/codegen")
public class WorkflowDebugController {

    @Resource
    private AppService appService;

    @Resource
    private CodeGenWorkflowRunner codeGenWorkflowRunner;

    @AuthCheck(mustRole = UserConstant.ADMIN_ROLE)
    @GetMapping(value = "/debug", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> debug(@RequestParam Long appId,
                                               @RequestParam String message) {
        ThrowUtils.throwIf(appId == null || appId <= 0, ErrorCode.PARAMS_ERROR, "应用 ID 错误");
        ThrowUtils.throwIf(StrUtil.isBlank(message), ErrorCode.PARAMS_ERROR, "提示词不能为空");
        App app = appService.getById(appId);
        ThrowUtils.throwIf(app == null, ErrorCode.NOT_FOUND_ERROR, "应用不存在");
        CodeGenTypeEnum codeGenType = CodeGenTypeEnum.getEnumByValue(app.getCodeGenType());
        ThrowUtils.throwIf(codeGenType == null, ErrorCode.PARAMS_ERROR, "应用代码生成类型错误");
        return codeGenWorkflowRunner.run(appId, message, codeGenType, null)
                .map(chunk -> ServerSentEvent.<String>builder()
                        .data(JSONUtil.toJsonStr(new java.util.HashMap<>(Map.of("d", chunk))))
                        .build());
    }
}
