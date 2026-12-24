package com.gachibook;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration;

// 로그인은 자체 필터가 처리하므로 Spring Boot가 만드는 임시 사용자와 비밀번호를 끔
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class GachibookApplication {

    public static void main(String[] args) {
        SpringApplication.run(GachibookApplication.class, args);
    }
}
