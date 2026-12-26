package com.gachibook.program;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** 프로그램에 붙인 사진 (006 data-model 2장) */
@Embeddable
public class ProgramImage {

    @Column(nullable = false)
    private int position;

    @Column(nullable = false)
    private long imageId;

    protected ProgramImage() {
    }

    ProgramImage(int position, long imageId) {
        this.position = position;
        this.imageId = imageId;
    }

    public long getImageId() {
        return imageId;
    }
}
