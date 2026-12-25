package com.gachibook.common.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LocalFileStorageTest {

    private static final String KEY = "images/profile/a.jpg";

    @TempDir
    Path dir;

    private LocalFileStorage storage;

    @BeforeEach
    void create() {
        storage = new LocalFileStorage(new LocalStorageProperties(dir, "http://files.test"));
    }

    @Test
    void 지운_파일만_없어진다() {
        storage.save(KEY, new byte[] {1}, "image/jpeg");
        storage.save("images/profile/b.jpg", new byte[] {2}, "image/jpeg");

        storage.delete(KEY);

        assertThat(dir.resolve(KEY)).doesNotExist();
        assertThat(dir.resolve("images/profile/b.jpg")).exists();
    }

    @Test
    void 없는_파일을_지워도_성공이다() {
        storage.delete(KEY);
        storage.save(KEY, new byte[] {1}, "image/jpeg");
        storage.delete(KEY);
        storage.delete(KEY);
    }

    @Test
    void 지우지_못하면_알린다() throws Exception {
        Files.createDirectories(dir.resolve(KEY).resolve("안의 폴더"));

        assertThatThrownBy(() -> storage.delete(KEY)).isInstanceOf(UncheckedIOException.class);
    }
}
