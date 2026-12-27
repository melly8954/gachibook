package com.gachibook.common.privacy;

/** 목록에 보일 이메일 가리기 (011 FR-004). 응답에 원본이 남지 않게 서버에서 가린다 */
public final class EmailMask {

    private static final int HEAD = 2;

    private EmailMask() {
    }

    /** 아이디의 처음 2글자와 도메인만 남긴 이메일. 아이디가 2글자 이하이면 첫 글자만 남긴다 */
    public static String mask(String email) {
        int at = email.lastIndexOf('@');
        // 별표의 수를 늘 같게 해 아이디의 길이를 알 수 없음
        return email.substring(0, at > HEAD ? HEAD : 1) + "***" + email.substring(at);
    }
}
