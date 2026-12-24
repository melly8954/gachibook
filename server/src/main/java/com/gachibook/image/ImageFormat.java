package com.gachibook.image;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

/** 올릴 수 있는 사진 형식 (001 FR-021) */
enum ImageFormat {

    JPEG("image/jpeg", "jpg"),
    PNG("image/png", "png"),
    WEBP("image/webp", "webp");

    private static final byte[] JPEG_MAGIC = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF};
    private static final byte[] PNG_MAGIC = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};
    private static final byte[] RIFF = "RIFF".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] WEBP_MAGIC = "WEBP".getBytes(StandardCharsets.US_ASCII);

    private final String contentType;
    private final String extension;

    ImageFormat(String contentType, String extension) {
        this.contentType = contentType;
        this.extension = extension;
    }

    /** 파일 이름과 요청의 형식 값은 속일 수 있어 내용의 앞부분으로 판단 */
    static Optional<ImageFormat> detect(byte[] file) {
        if (hasAt(file, 0, JPEG_MAGIC)) {
            return Optional.of(JPEG);
        }
        if (hasAt(file, 0, PNG_MAGIC)) {
            return Optional.of(PNG);
        }
        // RIFF 다음 4바이트는 파일 크기
        if (hasAt(file, 0, RIFF) && hasAt(file, 8, WEBP_MAGIC)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    /** 쓰고 나면 dispose해야 한다 */
    ImageReader openReader(byte[] file) {
        ImageReader reader = ImageIO.getImageReadersByFormatName(name()).next();
        reader.setInput(new MemoryCacheImageInputStream(new ByteArrayInputStream(file)), true, true);
        return reader;
    }

    String contentType() {
        return contentType;
    }

    String extension() {
        return extension;
    }

    private static boolean hasAt(byte[] file, int from, byte[] expected) {
        int to = from + expected.length;
        return file.length >= to && Arrays.equals(file, from, to, expected, 0, expected.length);
    }
}
