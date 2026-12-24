package com.gachibook.image;

import com.gachibook.common.security.PrincipalType;
import java.util.Locale;

/** 사진의 용도 (001 FR-021) */
public enum ImagePurpose {

    PROFILE(PrincipalType.MEMBER),
    PROGRAM(PrincipalType.MEMBER),
    BANNER(PrincipalType.OPERATOR),
    NOTICE(PrincipalType.OPERATOR);

    private final PrincipalType uploaderType;

    ImagePurpose(PrincipalType uploaderType) {
        this.uploaderType = uploaderType;
    }

    /** 이 용도로 올릴 수 있는 주체 */
    PrincipalType uploaderType() {
        return uploaderType;
    }

    /** 저장소에서 용도를 나누는 폴더 이름 */
    String folder() {
        return name().toLowerCase(Locale.ROOT);
    }
}
