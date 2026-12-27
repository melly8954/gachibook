package com.gachibook.image;

/** 올릴 때 함께 만드는 줄인 사진의 크기 (007 research R8) */
public enum ImageSize {

    /** 카드, 링크 미리보기, 프로필 사진 */
    SMALL(800),
    /** 상세의 넘겨 보기, 공지 본문 */
    LARGE(1600);

    private final int maxSide;

    ImageSize(int maxSide) {
        this.maxSide = maxSide;
    }

    /** 긴 변의 최대 픽셀 */
    int maxSide() {
        return maxSide;
    }
}
