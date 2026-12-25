package com.gachibook.image;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.security.AuthenticatedPrincipal;
import com.gachibook.common.storage.FileStorage;
import com.gachibook.image.ImageProcessor.ProcessedImage;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ImageUploadService {

    private final FileStorage storage;
    private final StoredImageRepository images;
    private final ImageProperties properties;
    private final UploadedImages views;

    public ImageUploadService(FileStorage storage, StoredImageRepository images,
            ImageProperties properties, UploadedImages views) {
        this.storage = storage;
        this.images = images;
        this.properties = properties;
        this.views = views;
    }

    /** 사진 한 장의 검사와 저장. 조건을 어기면 아무것도 저장하지 않는다 (001 FR-021) */
    // 사진 처리와 파일 저장은 오래 걸려 DB 연결을 붙잡지 않게 트랜잭션으로 묶지 않음
    public UploadedImage upload(byte[] file, ImagePurpose purpose, AuthenticatedPrincipal uploader) {
        if (purpose.uploaderType() != uploader.type()) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("purpose", "여기서는 올릴 수 없는 용도의 사진이에요.")));
        }
        ImageFormat format = ImageValidator.validate(file, properties.maxFileSize());
        ProcessedImage processed = ImageProcessor.process(file, format);

        // 주소를 짐작해 남의 사진을 찾지 못하게 무작위 이름 사용
        String key = "images/" + purpose.folder() + "/" + UUID.randomUUID() + "." + format.extension();
        // DB에 먼저 남기면 파일 저장이 실패했을 때 열리지 않는 사진이 생김
        storage.save(key, processed.content(), format.contentType());
        StoredImage image = images.save(new StoredImage(key, purpose, format.contentType(), processed.content().length,
                processed.width(), processed.height(), uploader.type(), uploader.id()));
        return views.toView(image);
    }
}
