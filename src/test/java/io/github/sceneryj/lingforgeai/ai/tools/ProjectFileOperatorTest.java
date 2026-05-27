package io.github.sceneryj.lingforgeai.ai.tools;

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

    @Test
    void readFileRangeReturnsBoundedLines() throws Exception {
        long appId = System.nanoTime();
        Path page = ToolFileResolver.resolveInProject(appId, "src/pages/Home.vue");
        Files.createDirectories(page.getParent());
        Files.writeString(page, String.join("\n", "line1", "line2", "line3", "line4", "line5"));

        ToolContext context = new ToolContext(Map.of(ToolContextUtils.APP_ID_KEY, appId));
        String result = projectFileOperator.readFileRange("src/pages/Home.vue", 2, 4, context);

        Assertions.assertTrue(result.contains("2: line2"));
        Assertions.assertTrue(result.contains("4: line4"));
        Assertions.assertFalse(result.contains("1: line1"));
        Assertions.assertFalse(result.contains("5: line5"));
    }
}
