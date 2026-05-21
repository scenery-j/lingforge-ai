package com.yupi.yuaicodemother.ai.tools;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

class ProjectFileOperatorTest {

    private final ProjectFileOperator projectFileOperator = new ProjectFileOperator(new ToolExecutionModeRegistry());

    @Test
    void writeAndReadFile() {
        long appId = System.nanoTime();
        ToolContext context = new ToolContext(Map.of(ToolContextUtils.APP_ID_KEY, appId));

        String writeResult = projectFileOperator.writeFile("src/App.vue", "<template>Hello</template>", context);
        String readResult = projectFileOperator.readFile("src/App.vue", context);

        Assertions.assertTrue(writeResult.contains("文件写入成功"));
        Assertions.assertTrue(writeResult.contains("新建文件"));
        Assertions.assertEquals("<template>Hello</template>", readResult);
    }

    @Test
    void protectImportantFileDeletion() throws Exception {
        long appId = System.nanoTime();
        Path packageJson = ToolFileResolver.resolveInProject(appId, "package.json");
        Files.createDirectories(packageJson.getParent());
        Files.writeString(packageJson, "{}");

        ToolContext context = new ToolContext(Map.of(ToolContextUtils.APP_ID_KEY, appId));
        String result = projectFileOperator.deleteFile("package.json", context);

        Assertions.assertTrue(result.contains("不允许删除重要文件"));
        Assertions.assertTrue(Files.exists(packageJson));
    }
}
