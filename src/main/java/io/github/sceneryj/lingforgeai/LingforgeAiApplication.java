package io.github.sceneryj.lingforgeai;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("io.github.sceneryj.lingforgeai.mapper")
public class LingforgeAiApplication {

    public static void main(String[] args) {
        SpringApplication.run(LingforgeAiApplication.class, args);
    }

}
