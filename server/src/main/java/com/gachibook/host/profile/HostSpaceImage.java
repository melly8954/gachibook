package com.gachibook.host.profile;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 호스트의 공간 사진 (005 data-model 2장) */
@Embeddable
public class HostSpaceImage {

    @Column(nullable = false)
    private int sortOrder;

    @Column(nullable = false)
    private long imageId;

    protected HostSpaceImage() {
    }

    HostSpaceImage(int sortOrder, long imageId) {
        this.sortOrder = sortOrder;
        this.imageId = imageId;
    }

    public long getImageId() {
        return imageId;
    }
}
