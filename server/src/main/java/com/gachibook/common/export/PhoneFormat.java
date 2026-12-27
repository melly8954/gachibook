package com.gachibook.common.export;

/** 파일에 적는 원본 연락처의 모양 (011 research R7). packages/shared/src/format/phone.ts와 같은 규칙 */
public final class PhoneFormat {

    private PhoneFormat() {
    }

    /**
     * 하이픈을 넣은 연락처. 예: 010-1234-5678, 02-123-4567
     *
     * @param phone 숫자만 담은 저장 형태
     */
    public static String format(String phone) {
        return phone.replaceFirst("^(02|\\d{3})(\\d{3,4})(\\d{4})$", "$1-$2-$3");
    }
}
