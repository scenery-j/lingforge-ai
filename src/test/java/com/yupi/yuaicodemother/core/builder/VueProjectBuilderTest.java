package com.yupi.yuaicodemother.core.builder;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;

class VueProjectBuilderTest {

    @TempDir
    Path tempDir;

    @Test
    void reuseExistingDistWhenRequested() throws Exception {
        Path packageJson = tempDir.resolve("package.json");
        Path dist = tempDir.resolve("dist");
        Files.writeString(packageJson, "{}");
        Files.createDirectories(dist);
        Files.setLastModifiedTime(dist, FileTime.fromMillis(System.currentTimeMillis() + 10_000));

        VueProjectBuilder builder = new VueProjectBuilder();
        VueProjectBuilder.BuildResult result = builder.buildProjectWithResult(tempDir.toString(), true);

        Assertions.assertTrue(result.success());
        Assertions.assertTrue(result.message().contains("已复用"));
    }
}
