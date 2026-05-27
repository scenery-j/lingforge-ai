package io.github.sceneryj.lingforgeai.service;

import io.github.sceneryj.lingforgeai.constant.AppConstant;
import io.github.sceneryj.lingforgeai.model.entity.App;
import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

class AppFileCleanupServiceTest {

    private final AppFileCleanupService cleanupService = new AppFileCleanupService();

    @Test
    void cleanupAppFilesShouldDeleteGeneratedAndDeployedDirectories() throws IOException {
        long appId = System.currentTimeMillis();
        String deployKey = "test" + appId;
        Path generatedDir = Path.of(AppConstant.CODE_OUTPUT_ROOT_DIR,
                CodeGenTypeEnum.VUE_PROJECT.getValue() + "_" + appId);
        Path deployedDir = Path.of(AppConstant.CODE_DEPLOY_ROOT_DIR, deployKey);
        Files.createDirectories(generatedDir);
        Files.createDirectories(deployedDir);
        Files.writeString(generatedDir.resolve("index.html"), "hello");
        Files.writeString(deployedDir.resolve("index.html"), "hello");

        App app = new App();
        app.setId(appId);
        app.setCodeGenType(CodeGenTypeEnum.VUE_PROJECT.getValue());
        app.setDeployKey(deployKey);

        cleanupService.cleanupAppFiles(app);

        Assertions.assertFalse(Files.exists(generatedDir));
        Assertions.assertFalse(Files.exists(deployedDir));
    }

    @Test
    void cleanupAppFilesShouldRejectTraversalDeployKey() throws IOException {
        long appId = System.currentTimeMillis();
        Path root = Path.of(AppConstant.CODE_DEPLOY_ROOT_DIR).toAbsolutePath().normalize();
        Files.createDirectories(root);
        Path outside = root.getParent().resolve("should-not-delete-" + appId);
        Files.createDirectories(outside);

        App app = new App();
        app.setId(appId);
        app.setCodeGenType(CodeGenTypeEnum.HTML.getValue());
        app.setDeployKey(".." + File.separator + outside.getFileName());

        cleanupService.cleanupAppFiles(app);

        Assertions.assertTrue(Files.exists(outside));
        Files.deleteIfExists(outside);
    }
}
