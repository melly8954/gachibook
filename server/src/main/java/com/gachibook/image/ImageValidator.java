package com.gachibook.image;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.io.IOException;
import javax.imageio.ImageReader;
import org.springframework.util.unit.DataSize;

/** 올린 사진의 조건 검사 (001 FR-021) */
final class ImageValidator {

    // 001 FR-021: 풀린 사진은 픽셀마다 메모리를 쓴다. 용량이 작아도 픽셀이 매우 많은 파일이 서버 메모리를 다 쓰지 못하게 막는다
    private static final int MAX_SIDE = 8000;

    private ImageValidator() {
    }

    /** 조건을 어기면 이유가 담긴 예외를 던지고, 맞으면 실제 형식을 돌려준다 */
    static ImageFormat validate(byte[] file, DataSize maxFileSize) {
        if (file.length > maxFileSize.toBytes()) {
            throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE);
        }
        ImageFormat format = ImageFormat.detect(file)
                .orElseThrow(() -> new BusinessException(ErrorCode.IMAGE_INVALID_TYPE));
        // 사진을 풀지 않고 머리글만 읽음
        ImageReader reader = format.openReader(file);
        try {
            if (reader.getWidth(0) > MAX_SIDE || reader.getHeight(0) > MAX_SIDE) {
                throw new BusinessException(ErrorCode.IMAGE_TOO_LARGE_DIMENSION);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (IOException | RuntimeException e) {
            // 깨진 파일은 라이브러리마다 다른 예외를 던짐
            throw new BusinessException(ErrorCode.IMAGE_INVALID_TYPE);
        } finally {
            reader.dispose();
        }
        return format;
    }
}
