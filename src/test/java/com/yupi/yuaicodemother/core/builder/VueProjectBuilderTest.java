package com.yupi.yuaicodemother.core.builder;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;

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

    @Test
    void previewInstrumentationConfigIsCreatedOutsideProjectAndOnlyUsesDataLoc() throws Exception {
        Files.writeString(tempDir.resolve("vite.config.js"), "export default {}\n");
        VuePreviewInstrumentationConfigFactory factory = new VuePreviewInstrumentationConfigFactory();

        Path configPath = factory.createTempConfig(tempDir);
        String configContent = Files.readString(configPath);

        Assertions.assertFalse(configPath.normalize().startsWith(tempDir.normalize()));
        Assertions.assertTrue(configContent.contains("data-loc"));
        Assertions.assertFalse(configContent.contains("data-element-id"));
        Assertions.assertTrue(configContent.contains("loadConfigFromFile"));
        Assertions.assertTrue(configContent.contains("@vue/compiler-sfc"));
        Assertions.assertTrue(configContent.contains("@vue/compiler-dom"));
        Assertions.assertTrue(configContent.contains("MagicString"));
        Assertions.assertFalse(configContent.contains("function parseStartTag"));
        Assertions.assertFalse(configContent.contains("function findTagEnd"));

        Files.deleteIfExists(configPath);
    }

    @Test
    void previewInstrumentedDistIsNotReusableForPlainBuild() throws Exception {
        Path packageJson = tempDir.resolve("package.json");
        Path dist = tempDir.resolve("dist");
        Files.writeString(packageJson, "{}");
        Files.createDirectories(dist);
        Files.writeString(dist.resolve(VueProjectBuilder.PREVIEW_INSTRUMENTATION_MARKER), "preview");
        Files.setLastModifiedTime(dist, FileTime.fromMillis(System.currentTimeMillis() + 10_000));

        RecordingVueProjectBuilder builder = new RecordingVueProjectBuilder();
        VueProjectBuilder.BuildResult result = builder.buildProjectWithResult(tempDir.toString(), true);

        Assertions.assertFalse(builder.reusedDist);
        Assertions.assertTrue(builder.installCalled);
        Assertions.assertFalse(result.success());

        Files.walk(dist)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> path.toFile().delete());
    }

    @Test
    void previewBuildAddsDataLocToDistWithoutChangingVueSource() throws Exception {
        Path frontendNodeModules = Path.of("yu-ai-code-mother-frontend", "node_modules").toAbsolutePath();
        if (!Files.exists(frontendNodeModules.resolve("vite")) || !Files.exists(frontendNodeModules.resolve("vue"))) {
            return;
        }
        Files.writeString(tempDir.resolve("package.json"), """
                {
                  "type": "module",
                  "scripts": { "build": "vite build" },
                  "dependencies": {
                    "vue": "^3.5.17",
                    "@vitejs/plugin-vue": "^6.0.0",
                    "vite": "^7.0.0"
                  }
                }
                """);
        Files.writeString(tempDir.resolve("index.html"), """
                <div id="app"></div><script type="module" src="/src/main.js"></script>
                """);
        Files.writeString(tempDir.resolve("vite.config.js"), """
                import { defineConfig } from 'vite'
                import vue from '@vitejs/plugin-vue'
                export default defineConfig({ base: './', plugins: [vue()] })
                """);
        Path srcDir = tempDir.resolve("src");
        Files.createDirectories(srcDir);
        Files.createSymbolicLink(tempDir.resolve("node_modules"), frontendNodeModules);
        Files.writeString(srcDir.resolve("main.js"), """
                import { createApp } from 'vue'
                import App from './App.vue'
                createApp(App).mount('#app')
                """);
        Path appVue = srcDir.resolve("App.vue");
        String source = """
                <template>
                  <main class="page">
                    <h1>Hello</h1>
                  </main>
                </template>
                """;
        Files.writeString(appVue, source);

        VueProjectBuilder.BuildResult result = new VueProjectBuilder()
                .buildProjectWithResult(tempDir.toString(), false);
        StringBuilder builtJs = new StringBuilder();
        Files.walk(tempDir.resolve("dist"))
                .filter(path -> path.toString().endsWith(".js"))
                .forEach(path -> {
                    try {
                        builtJs.append(Files.readString(path)).append('\n');
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });

        Assertions.assertTrue(result.success(), result.message());
        Assertions.assertEquals(source, Files.readString(appVue));
        Assertions.assertTrue(builtJs.toString().contains("data-loc"));
        Assertions.assertTrue(builtJs.toString().contains("src/App.vue:2"));
        Assertions.assertFalse(builtJs.toString().contains("data-element-id"));
    }

    @Test
    void previewBuildKeepsSelfClosingTagsValid() throws Exception {
        Path frontendNodeModules = Path.of("yu-ai-code-mother-frontend", "node_modules").toAbsolutePath();
        if (!Files.exists(frontendNodeModules.resolve("vite")) || !Files.exists(frontendNodeModules.resolve("vue"))) {
            return;
        }
        Files.writeString(tempDir.resolve("package.json"), """
                {
                  "type": "module",
                  "scripts": { "build": "vite build" },
                  "dependencies": {
                    "vue": "^3.5.17",
                    "@vitejs/plugin-vue": "^6.0.0",
                    "vite": "^7.0.0"
                  }
                }
                """);
        Files.writeString(tempDir.resolve("index.html"), """
                <div id="app"></div><script type="module" src="/src/main.js"></script>
                """);
        Files.writeString(tempDir.resolve("vite.config.js"), """
                import { defineConfig } from 'vite'
                import vue from '@vitejs/plugin-vue'
                export default defineConfig({ base: './', plugins: [vue()] })
                """);
        Path srcDir = tempDir.resolve("src");
        Files.createDirectories(srcDir);
        Files.createSymbolicLink(tempDir.resolve("node_modules"), frontendNodeModules);
        Files.writeString(srcDir.resolve("main.js"), """
                import { createApp } from 'vue'
                import App from './App.vue'
                createApp(App).mount('#app')
                """);
        Path appVue = srcDir.resolve("App.vue");
        String source = """
                <template>
                  <section>
                    <img class="avatar" src="data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///ywAAAAAAQABAAACAUwAOw==" />
                    <input class="name" />
                  </section>
                </template>
                """;
        Files.writeString(appVue, source);

        VueProjectBuilder.BuildResult result = new VueProjectBuilder()
                .buildProjectWithResult(tempDir.toString(), false);

        Assertions.assertTrue(result.success(), result.message());
        Assertions.assertEquals(source, Files.readString(appVue));
    }

    @Test
    void previewBuildKeepsGreaterThanInsideAttributeExpressionsValid() throws Exception {
        Path frontendNodeModules = Path.of("yu-ai-code-mother-frontend", "node_modules").toAbsolutePath();
        if (!Files.exists(frontendNodeModules.resolve("vite")) || !Files.exists(frontendNodeModules.resolve("vue"))) {
            return;
        }
        Files.writeString(tempDir.resolve("package.json"), """
                {
                  "type": "module",
                  "scripts": { "build": "vite build" },
                  "dependencies": {
                    "vue": "^3.5.17",
                    "@vitejs/plugin-vue": "^6.0.0",
                    "vite": "^7.0.0"
                  }
                }
                """);
        Files.writeString(tempDir.resolve("index.html"), """
                <div id="app"></div><script type="module" src="/src/main.js"></script>
                """);
        Files.writeString(tempDir.resolve("vite.config.js"), """
                import { defineConfig } from 'vite'
                import vue from '@vitejs/plugin-vue'
                export default defineConfig({ base: './', plugins: [vue()] })
                """);
        Path srcDir = tempDir.resolve("src");
        Files.createDirectories(srcDir);
        Files.createSymbolicLink(tempDir.resolve("node_modules"), frontendNodeModules);
        Files.writeString(srcDir.resolve("main.js"), """
                import { createApp } from 'vue'
                import App from './App.vue'
                createApp(App).mount('#app')
                """);
        Path appVue = srcDir.resolve("App.vue");
        String source = """
                <template>
                  <main>
                    <aside class="related-news" v-if="relatedNews.length > 0">
                      <h2>Related</h2>
                    </aside>
                  </main>
                </template>
                <script setup>
                const relatedNews = [1]
                </script>
                """;
        Files.writeString(appVue, source);

        VueProjectBuilder.BuildResult result = new VueProjectBuilder()
                .buildProjectWithResult(tempDir.toString(), false);

        Assertions.assertTrue(result.success(), result.message());
        Assertions.assertEquals(source, Files.readString(appVue));
    }

    @Test
    void previewBuildHandlesMultilineDirectivesAndSkipsComponentEntryTags() throws Exception {
        Path frontendNodeModules = Path.of("yu-ai-code-mother-frontend", "node_modules").toAbsolutePath();
        if (!Files.exists(frontendNodeModules.resolve("vite")) || !Files.exists(frontendNodeModules.resolve("vue"))) {
            return;
        }
        Files.writeString(tempDir.resolve("package.json"), """
                {
                  "type": "module",
                  "scripts": { "build": "vite build" },
                  "dependencies": {
                    "vue": "^3.5.17",
                    "@vitejs/plugin-vue": "^6.0.0",
                    "vite": "^7.0.0"
                  }
                }
                """);
        Files.writeString(tempDir.resolve("index.html"), """
                <div id="app"></div><script type="module" src="/src/main.js"></script>
                """);
        Files.writeString(tempDir.resolve("vite.config.js"), """
                import { defineConfig } from 'vite'
                import vue from '@vitejs/plugin-vue'
                export default defineConfig({ base: './', plugins: [vue()] })
                """);
        Path srcDir = tempDir.resolve("src");
        Files.createDirectories(srcDir);
        Files.createSymbolicLink(tempDir.resolve("node_modules"), frontendNodeModules);
        Files.writeString(srcDir.resolve("main.js"), """
                import { createApp } from 'vue'
                import App from './App.vue'
                createApp(App).mount('#app')
                """);
        Path appVue = srcDir.resolve("App.vue");
        String source = """
                <template>
                  <main>
                    <MyPanel>
                      <button
                        class="cta"
                        :style="{ transitionDelay: `${index * 0.1}s` }"
                        @click="count > 0 && count--"
                      >
                        Save
                      </button>
                    </MyPanel>
                  </main>
                </template>
                <script setup>
                import MyPanel from './MyPanel.vue'
                const index = 1
                const count = 2
                </script>
                """;
        Files.writeString(appVue, source);
        Files.writeString(srcDir.resolve("MyPanel.vue"), """
                <template><section><slot /></section></template>
                """);

        VueProjectBuilder.BuildResult result = new VueProjectBuilder()
                .buildProjectWithResult(tempDir.toString(), false);
        StringBuilder builtJs = new StringBuilder();
        Files.walk(tempDir.resolve("dist"))
                .filter(path -> path.toString().endsWith(".js"))
                .forEach(path -> {
                    try {
                        builtJs.append(Files.readString(path)).append('\n');
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                });
        String output = builtJs.toString();

        Assertions.assertTrue(result.success(), result.message());
        Assertions.assertEquals(source, Files.readString(appVue));
        Assertions.assertTrue(output.contains("src/App.vue:4"));
        Assertions.assertFalse(output.contains("src/App.vue:3"));
    }

    private static class RecordingVueProjectBuilder extends VueProjectBuilder {

        private boolean reusedDist;
        private boolean installCalled;

        @Override
        protected BuildResult reuseExistingDist(Path distDir) {
            reusedDist = true;
            return super.reuseExistingDist(distDir);
        }

        @Override
        protected BuildResult executeNpmInstall(Path projectDir) {
            installCalled = true;
            return new BuildResult(false, "stop before real npm install");
        }
    }
}
