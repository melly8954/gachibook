package com.gachibook.image;

import jakarta.servlet.MultipartConfigElement;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.servlet.MultipartConfigFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.unit.DataSize;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ImageProperties.class)
public class ImageUploadConfig {

    // 최대 용량에 딱 맞는 사진이 요청 한도에 먼저 걸리지 않게 하는 multipart 머리글 몫 (001 research R8)
    private static final DataSize MULTIPART_OVERHEAD = DataSize.ofMegabytes(1);

    // spring.servlet.multipart 설정을 따로 두면 사진 용량과 어긋날 수 있어 한 값에서 계산
    @Bean
    MultipartConfigElement multipartConfigElement(ImageProperties image) {
        MultipartConfigFactory factory = new MultipartConfigFactory();
        factory.setMaxFileSize(image.maxFileSize());
        factory.setMaxRequestSize(DataSize.ofBytes(image.maxFileSize().toBytes() + MULTIPART_OVERHEAD.toBytes()));
        return factory.createMultipartConfig();
    }
}
