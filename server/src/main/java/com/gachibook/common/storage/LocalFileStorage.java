package com.gachibook.common.storage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/** 개발과 테스트에서 쓰는 로컬 디스크 저장소 */
@Component
@ConditionalOnProperty(name = "gachibook.storage.type", havingValue = "local")
@EnableConfigurationProperties(LocalStorageProperties.class)
class LocalFileStorage implements FileStorage {

    private final LocalStorageProperties properties;

    LocalFileStorage(LocalStorageProperties properties) {
        this.properties = properties;
    }

    @Override
    public void save(String key, byte[] content, String contentType) {
        Path file = properties.localDir().resolve(key);
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(properties.localDir().resolve(key));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public String urlOf(String key) {
        return properties.baseUrl() + LocalFileServingConfig.PATH + key;
    }
}
