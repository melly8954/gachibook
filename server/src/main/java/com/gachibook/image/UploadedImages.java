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
        return imageId == null ? null : images.findById(imageId)
                .map(image -> toView(image, ImageSize.SMALL)).orElse(null);
    }

    /** 이미 읽은 사진을 줄인 사진의 주소와 크기로 변환 */
    public UploadedImage toView(StoredImage image, ImageSize size) {
        SizedImage sized = files.find(image, size);
        return new UploadedImage(image.getId(), sized.url(), sized.width(), sized.height());
    }

    /** 이미 읽은 사진을 원본의 주소와 크기로 변환. 올리기 응답과 여러 장을 한 번에 조회한 곳에서 쓴다 */
    public UploadedImage toView(StoredImage image) {
        return new UploadedImage(image.getId(), storage.urlOf(image.getStorageKey()), image.getWidth(),
                image.getHeight());
    }
}
