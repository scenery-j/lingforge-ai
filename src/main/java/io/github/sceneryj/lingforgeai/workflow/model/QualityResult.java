package io.github.sceneryj.lingforgeai.workflow.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 代码质量检查结果。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QualityResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Boolean valid;
    private List<String> errors;
    private List<String> suggestions;

    public boolean passed() {
        return Boolean.TRUE.equals(valid);
    }

    public static QualityResult pass() {
        return QualityResult.builder()
                .valid(true)
                .errors(List.of())
                .suggestions(List.of())
                .build();
    }

    public static QualityResult fail(String error, String suggestion) {
        return QualityResult.builder()
                .valid(false)
                .errors(List.of(error))
                .suggestions(List.of(suggestion))
                .build();
    }
}
