package com.gachibook.host.profile;

import java.util.regex.Pattern;

/** 사업자등록번호의 규칙. 자릿수만 확인하고 실제로 있는 번호인지는 운영자가 심사한다 (005 research R10) */
final class BusinessNumber {

    static final int LENGTH = 10;

    private static final Pattern STORED = Pattern.compile("[0-9]{" + LENGTH + "}");

    private BusinessNumber() {
    }

    /** 숫자만 남긴 저장 형태 */
    static String normalize(String number) {
        return number.strip().replace("-", "");
    }

    static boolean isValid(String number) {
        return number != null && STORED.matcher(normalize(number)).matches();
    }
}
