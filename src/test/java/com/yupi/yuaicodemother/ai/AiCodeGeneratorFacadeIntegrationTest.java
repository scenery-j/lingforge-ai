package com.yupi.yuaicodemother.ai;

import com.yupi.yuaicodemother.core.AiCodeGeneratorFacade;
import com.yupi.yuaicodemother.model.enums.CodeGenTypeEnum;
import jakarta.annotation.Resource;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class AiCodeGeneratorFacadeIntegrationTest {

    @Resource
    private AiCodeGeneratorFacade aiCodeGeneratorFacade;

    @Test
    void generateHtmlCode() {
        var result = aiCodeGeneratorFacade.generateAndSaveCode("做个程序员鱼皮的博客，不超过 20 行",
                CodeGenTypeEnum.HTML, 1L);
        Assertions.assertNotNull(result);
    }

    @Test
    void generateMultiFileCode() {
        var result = aiCodeGeneratorFacade.generateAndSaveCode("做个程序员鱼皮的留言板",
                CodeGenTypeEnum.MULTI_FILE, 1L);
        Assertions.assertNotNull(result);
    }

    @Test
    void testChatMemory() {
        var firstResult = aiCodeGeneratorFacade.generateAndSaveCode("做个程序员鱼皮的工具网站，总代码量不超过 20 行",
                CodeGenTypeEnum.HTML, 1L);
        Assertions.assertNotNull(firstResult);
        var secondResult = aiCodeGeneratorFacade.generateAndSaveCode("不要生成网站，告诉我你刚刚做了什么？",
                CodeGenTypeEnum.HTML, 1L);
        Assertions.assertNotNull(secondResult);
    }
}
