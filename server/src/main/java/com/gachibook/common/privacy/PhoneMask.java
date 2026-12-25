package com.gachibook.common.privacy;

/** 목록에 보일 연락처 가리기 (011 FR-004). 응답에 원본이 남지 않게 서버에서 가린다 */
public final class PhoneMask {

    private static final int TAIL = 4;

    private PhoneMask() {
    }

    /**
     * 앞 번호와 끝 4자리만 남긴 연락처
     *
     * @param phone 숫자만 담은 저장 형태
     */
    public static String mask(String phone) {
        // 지역 번호는 서울만 두 자리
        int head = phone.startsWith("02") ? 2 : 3;
        return phone.substring(0, head) + "-****-" + phone.substring(phone.length() - TAIL);
    }
}
