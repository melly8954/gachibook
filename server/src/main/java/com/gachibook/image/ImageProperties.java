package com.gachibook.image;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * 사진 올리기 설정
 *
 * @param maxFileSize 올리는 사진 한 장의 최대 용량
 */
@ConfigurationProperties("gachibook.image")
public record ImageProperties(DataSize maxFileSize) {
}
