package com.gachibook.image;

import com.gachibook.common.storage.FileStorage;
import com.gachibook.image.ImageFiles.SizedImage;
import org.springframework.stereotype.Component;

/** 저장한 사진을 응답에 담는 모양으로 바꾸는 도구 */
@Component
public class UploadedImages {

    private final StoredImageRepository images;
    private final FileStorage storage;
    private final ImageFiles files;

    public UploadedImages(StoredImageRepository images, FileStorage storage, ImageFiles files) {
        this.images = images;
        this.storage = storage;
        this.files = files;
    }

    /**
     * 프로필 사진으로 보일 줄인 사진 (007 research R8)
     *
     * @param imageId 사진이 없으면 null이고, 그때는 null을 돌려준다
     */
    public UploadedImage find(Long imageId) {
        return imageId == null ? null : images.findById(imageId).map(this::toProfileView).orElse(null);
    }

    private UploadedImage toProfileView(StoredImage image) {
        SizedImage small = files.find(image, ImageSize.SMALL);
        return new UploadedImage(image.getId(), small.url(), small.width(), small.height());
    }

    /** 올리기 응답. 원본의 주소와 크기를 준다 */
    UploadedImage toView(StoredImage image) {
        return new UploadedImage(image.getId(), storage.urlOf(image.getStorageKey()), image.getWidth(),
                image.getHeight());
    }
}
