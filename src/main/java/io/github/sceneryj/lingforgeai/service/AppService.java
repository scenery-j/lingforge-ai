package io.github.sceneryj.lingforgeai.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.service.IService;
import io.github.sceneryj.lingforgeai.model.dto.app.AppAddRequest;
import io.github.sceneryj.lingforgeai.model.dto.app.AppQueryRequest;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.model.entity.User;
import io.github.sceneryj.lingforgeai.model.vo.AppGenerationStatusVO;
import io.github.sceneryj.lingforgeai.model.vo.AppVO;
import io.github.sceneryj.lingforgeai.workflow.WorkflowStreamEvent;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 应用 服务层。
 *
 * @author LingForge AI Contributors
 */
public interface AppService extends IService<App> {

    /**
     * 通过对话生成应用代码（旧接口，保留兼容）
     */
    Flux<WorkflowStreamEvent> chatToGenCode(Long appId, String message, User loginUser);

    /**
     * 统一应用聊天（普通对话 + 代码生成）。
     *
     * @param appId     应用 ID
     * @param message   用户消息
     * @param loginUser 登录用户
     * @return 流式工作流事件
     */
    Flux<WorkflowStreamEvent> chat(Long appId, String message, User loginUser);

    /**
     * 获取应用生成状态，用于进入项目时判断是读历史、订阅运行中会话，还是首次启动生成。
     */
    AppGenerationStatusVO getGenerationStatus(Long appId, User loginUser);

    /**
     * 创建应用
     *
     * @param appAddRequest
     * @param loginUser
     * @return
     */
    Long createApp(AppAddRequest appAddRequest, User loginUser);

    /**
     * 应用部署
     *
     * @param appId     应用 ID
     * @param loginUser 登录用户
     * @return 可访问的部署地址
     */
    String deployApp(Long appId, User loginUser);

    /**
     * 异步生成应用截图并更新封面
     *
     * @param appId  应用ID
     * @param appUrl 应用访问URL
     */
    void generateAppScreenshotAsync(Long appId, String appUrl);

    /**
     * 获取应用封装类
     *
     * @param app
     * @return
     */
    AppVO getAppVO(App app);

    /**
     * 获取应用封装类列表
     *
     * @param appList
     * @return
     */
    List<AppVO> getAppVOList(List<App> appList);

    /**
     * 构造应用查询条件
     *
     * @param appQueryRequest
     * @return
     */
    QueryWrapper getQueryWrapper(AppQueryRequest appQueryRequest);

}
