package io.github.sceneryj.lingforgeai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Disabled;
import org.springframework.boot.test.context.SpringBootTest;

@Disabled("完整 Spring 上下文依赖本地数据库、Redis 和 AI API Key，默认单元测试不执行")
@SpringBootTest
class LingforgeAiApplicationTests {

    @Test
    void contextLoads() {
    }

}
