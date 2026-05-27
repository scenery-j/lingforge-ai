package io.github.sceneryj.lingforgeai.ai;

import io.github.sceneryj.lingforgeai.model.enums.CodeGenTypeEnum;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class AiCodeGenTypeRoutingServiceTest {

    private final AiCodeGenTypeRoutingService aiCodeGenTypeRoutingService = new AiCodeGenTypeRoutingService();

    @Test
    public void testParseCodeGenType() {
        Assertions.assertEquals(CodeGenTypeEnum.HTML, aiCodeGenTypeRoutingService.parseCodeGenType("html"));
        Assertions.assertEquals(CodeGenTypeEnum.MULTI_FILE,
                aiCodeGenTypeRoutingService.parseCodeGenType("推荐使用 multi_file 模式"));
        Assertions.assertEquals(CodeGenTypeEnum.VUE_PROJECT,
                aiCodeGenTypeRoutingService.parseCodeGenType("vue_project"));
        Assertions.assertNull(aiCodeGenTypeRoutingService.parseCodeGenType("unknown"));
        Assertions.assertNull(aiCodeGenTypeRoutingService.parseCodeGenType(null));
    }
}
