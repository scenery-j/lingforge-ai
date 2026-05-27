package io.github.sceneryj.lingforgeai.service;

import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import io.github.sceneryj.lingforgeai.constant.AppConstant;
import io.github.sceneryj.lingforgeai.model.entity.App;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.nio.file.Path;

/**
 * 应用文件清理服务。
 *
 * <p>删除应用时需要同步清理本地生成目录和部署目录，避免磁盘残留旧项目代码。
 * 所有待删除路径都必须位于预期根目录下，防止异常数据导致路径穿越删除。</p>
 */
@Slf4j
@Service
public class AppFileCleanupService {

    public void cleanupAppFiles(App app) {
        if (app == null || app.getId() == null) {
            return;
        }
        cleanupGeneratedCode(app);
        cleanupDeployedCode(app);
    }

    private void cleanupGeneratedCode(App app) {
        if (StrUtil.isBlank(app.getCodeGenType())) {
            log.warn("应用代码生成类型为空，跳过生成目录清理，appId={}", app.getId());
            return;
        }
        String dirName = app.getCodeGenType() + "_" + app.getId();
        deleteChildDirectory(AppConstant.CODE_OUTPUT_ROOT_DIR, dirName, "生成代码目录", app.getId());
    }

    private void cleanupDeployedCode(App app) {
        if (StrUtil.isBlank(app.getDeployKey())) {
            return;
        }
        deleteChildDirectory(AppConstant.CODE_DEPLOY_ROOT_DIR, app.getDeployKey(), "部署目录", app.getId());
    }

    private void deleteChildDirectory(String rootDir, String childName, String description, Long appId) {
        Path root = Path.of(rootDir).toAbsolutePath().normalize();
        Path target = root.resolve(childName).toAbsolutePath().normalize();
        if (!target.startsWith(root) || target.equals(root)) {
            log.warn("拒绝删除越界{}，appId={}, root={}, target={}", description, appId, root, target);
            return;
        }
        if (!FileUtil.exist(target.toFile())) {
            log.info("{}不存在，跳过清理，appId={}, path={}", description, appId, target);
            return;
        }
        boolean deleted = FileUtil.del(target.toFile());
        if (deleted) {
            log.info("应用{}清理完成，appId={}, path={}", description, appId, target);
        } else {
            log.warn("应用{}清理失败，appId={}, path={}", description, appId, target);
        }
    }
}
