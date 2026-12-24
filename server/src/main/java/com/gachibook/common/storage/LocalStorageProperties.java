package com.gachibook.common.storage;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 로컬 디스크 저장소 설정
 *
 * @param baseUrl 사진 주소의 앞부분. 휴대폰에서는 localhost가 휴대폰 자신이라 바꿀 수 있어야 한다
 */
@ConfigurationProperties("gachibook.storage")
public record LocalStorageProperties(Path localDir, String baseUrl) {
}
