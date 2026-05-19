package com.yupi.yuaicodemother.workflow.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.List;

/**
 * AI 生成的素材收集计划。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ImageCollectionPlan implements Serializable {

    private List<ImageSearchTask> contentImageTasks;

    private List<IllustrationTask> illustrationTasks;

    private List<DiagramTask> diagramTasks;

    private List<LogoTask> logoTasks;

    public static ImageCollectionPlan empty() {
        return new ImageCollectionPlan(List.of(), List.of(), List.of(), List.of());
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ImageSearchTask implements Serializable {

        private String query;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class IllustrationTask implements Serializable {

        private String query;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class DiagramTask implements Serializable {

        private String mermaidCode;

        private String description;
    }

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class LogoTask implements Serializable {

        private String description;
    }
}
