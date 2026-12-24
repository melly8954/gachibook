package com.gachibook.common.persistence;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;

/** 수정 요청의 버전 확인 도구. 서비스에서 데이터를 읽은 뒤 값을 바꾸기 전에 부른다 */
public final class VersionCheck {

    private VersionCheck() {
    }

    /**
     * 사용자가 화면에서 본 버전과 현재 버전의 비교. 다르면 001 FR-022에 따라 409 예외를 던진다
     *
     * <p>{@code @Version}은 서버가 방금 읽은 버전과 저장할 때의 버전만 비교한다. 사용자가 화면을 연 뒤 요청을 보내기 전에
     * 바뀐 것은 알 수 없으므로 요청의 버전을 따로 비교한다(001 research R7).
     */
    public static void requireSame(MutableEntity entity, long requestedVersion) {
        if (entity.getVersion() != requestedVersion) {
            throw new BusinessException(ErrorCode.CONFLICT_MODIFIED);
        }
    }
}
