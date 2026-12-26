package com.gachibook.image;

import com.gachibook.common.security.PrincipalType;
import java.util.Locale;

/** 사진의 용도 (001 FR-021) */
public enum ImagePurpose {

    PROFILE(PrincipalType.MEMBER, true),
    PROGRAM(PrincipalType.MEMBER, true),
    BANNER(PrincipalType.OPERATOR, false),
    NOTICE(PrincipalType.OPERATOR, false);

    private final PrincipalType uploaderType;
    private final boolean resized;

    ImagePurpose(PrincipalType uploaderType, boolean resized) {
        this.uploaderType = uploaderType;
        this.resized = resized;
    }

    /** 이 용도로 올릴 수 있는 주체 */
    PrincipalType uploaderType() {
        return uploaderType;
    }

    /** 줄인 사진도 함께 만드는 용도인지 (007 research R8) */
    boolean resized() {
        return resized;
    }

    /** 저장소에서 용도를 나누는 폴더 이름 */
    String folder() {
        return name().toLowerCase(Locale.ROOT);
    }
}
