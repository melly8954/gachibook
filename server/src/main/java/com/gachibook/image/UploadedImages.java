package com.gachibook.image;

import com.gachibook.common.storage.FileStorage;
import org.springframework.stereotype.Component;

/** 저장한 사진을 응답에 담는 모양으로 바꾸는 도구 */
@Component
public class UploadedImages {

    private final StoredImageRepository images;
    private final FileStorage storage;

    public UploadedImages(StoredImageRepository images, FileStorage storage) {
        this.images = images;
        this.storage = storage;
    }

    /** @param imageId 사진이 없으면 null이고, 그때는 null을 돌려준다 */
    public UploadedImage find(Long imageId) {
        return imageId == null ? null : images.findById(imageId).map(this::toView).orElse(null);
    }

    /** 이미 읽은 사진의 변환. 여러 장을 한 번에 조회한 곳에서 쓴다 */
    public UploadedImage toView(StoredImage image) {
        return new UploadedImage(image.getId(), storage.urlOf(image.getStorageKey()), image.getWidth(),
                image.getHeight());
    }
}
