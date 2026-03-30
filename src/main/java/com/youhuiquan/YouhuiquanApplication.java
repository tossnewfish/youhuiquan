package com.youhuiquan;

import com.youhuiquan.security.JwtProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties(JwtProperties.class)
public class YouhuiquanApplication {

    public static void main(String[] args) {
        SpringApplication.run(YouhuiquanApplication.class, args);
    }
}
