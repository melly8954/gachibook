package com.gachibook.common.persistence;

import org.postgresql.util.PSQLException;
import org.springframework.dao.DataIntegrityViolationException;

/** DB 제약 위반의 확인 도구. 서비스가 기능별 오류로 바꿀 때 쓴다 (003 research R9) */
public final class ConstraintViolations {

    private ConstraintViolations() {
    }

    /**
     * 그 이름의 제약이나 고유 인덱스를 어긴 예외인지 확인
     *
     * <p>오류 문장은 DB의 언어 설정에 따라 달라지므로, 문장에서 이름을 찾지 않고 드라이버가 따로 주는 값을 읽는다.
     */
    public static boolean isViolationOf(DataIntegrityViolationException e, String constraintName) {
        for (Throwable cause = e; cause != null; cause = cause.getCause()) {
            if (cause instanceof PSQLException sql && sql.getServerErrorMessage() != null) {
                return constraintName.equals(sql.getServerErrorMessage().getConstraint());
            }
        }
        return false;
    }
}
