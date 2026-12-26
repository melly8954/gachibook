package com.gachibook.image;

import com.gachibook.common.persistence.RecordEntity;
import com.gachibook.common.security.PrincipalType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;

/** 올린 사진 (001 data-model 3장) */
@Entity
public class StoredImage extends RecordEntity {

    @Column(nullable = false, unique = true)
    private String storageKey;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private ImagePurpose purpose;

    @Column(nullable = false, length = 20)
    private String contentType;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false)
    private int width;

    @Column(nullable = false)
    private int height;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private PrincipalType uploaderType;

    @Column(nullable = false)
    private long uploaderId;

    // 크기를 줄인 두 장을 함께 만들었는지. 파일 위치는 storageKey에서 정해진다 (007 research R8)
    @Column(nullable = false)
    private boolean resized;

    // 기록 데이터는 고치지 않는다는 규칙의 예외. 적으면 다음 정리 때 바로 지운다 (005 data-model 6장)
    private Instant deleteRequestedAt;

    protected StoredImage() {
    }

    StoredImage(String storageKey, ImagePurpose purpose, String contentType, long sizeBytes, int width,
            int height, PrincipalType uploaderType, long uploaderId, boolean resized) {
        this.storageKey = storageKey;
        this.purpose = purpose;
        this.contentType = contentType;
        this.sizeBytes = sizeBytes;
        this.width = width;
        this.height = height;
        this.uploaderType = uploaderType;
        this.uploaderId = uploaderId;
        this.resized = resized;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public ImagePurpose getPurpose() {
        return purpose;
    }

    public int getWidth() {
        return width;
    }

    public int getHeight() {
        return height;
    }

    public boolean isResized() {
        return resized;
    }

    public PrincipalType getUploaderType() {
        return uploaderType;
    }

    public long getUploaderId() {
        return uploaderId;
    }
}
