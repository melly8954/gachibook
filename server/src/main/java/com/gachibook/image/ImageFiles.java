package com.gachibook.image;

import com.gachibook.common.storage.FileStorage;
import com.gachibook.image.ImageProcessor.ProcessedImage;
import java.awt.Dimension;
import org.springframework.stereotype.Component;

/**
 * 사진 한 장이 저장소에 두는 파일들 (007 research R8)
 *
 * <p>줄인 사진의 위치와 크기는 DB에 적지 않고 원본의 위치와 크기에서 구한다.
 */
@Component
public class ImageFiles {

    private final FileStorage storage;

    public ImageFiles(FileStorage storage) {
        this.storage = storage;
    }

    /** 화면에 줄 사진 하나 */
    public record SizedImage(String url, int width, int height) {
    }

    /** 원본과 줄인 사진의 저장 */
    void save(String key, ImageFormat format, ProcessedImage image) {
        storage.save(key, image.content(), format.contentType());
        image.resized().forEach((size, content) ->
                storage.save(keyOf(key, size), content, ImageFormat.JPEG.contentType()));
    }

    /** 크기에 맞는 사진의 주소와 가로·세로. 줄인 사진을 만들지 않았으면 원본의 것이다 */
    public SizedImage find(StoredImage image, ImageSize size) {
        if (!image.isResized()) {
            return new SizedImage(storage.urlOf(image.getStorageKey()), image.getWidth(), image.getHeight());
        }
        Dimension fitted = ImageResizer.fit(image.getWidth(), image.getHeight(), size);
        return new SizedImage(storage.urlOf(keyOf(image.getStorageKey(), size)), fitted.width, fitted.height);
    }

    /** 사진 한 장의 파일을 모두 삭제. 일부만 지우고 실패해도 다시 부르면 나머지를 지운다 */
    public void delete(StoredImage image) {
        if (image.isResized()) {
            for (ImageSize size : ImageSize.values()) {
                storage.delete(keyOf(image.getStorageKey(), size));
            }
        }
        storage.delete(image.getStorageKey());
    }

    private static String keyOf(String originalKey, ImageSize size) {
        return originalKey.substring(0, originalKey.lastIndexOf('.')) + "-" + size.maxSide() + ".jpg";
    }
}
