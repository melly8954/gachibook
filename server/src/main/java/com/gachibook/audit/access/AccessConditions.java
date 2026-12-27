package com.gachibook.audit.access;

import com.gachibook.common.privacy.KeywordMask;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/** 검색하거나 내려받은 조건을 기록할 모양으로 모으는 도구. 빈칸은 조건이 아니다 (012 research R8) */
public final class AccessConditions {

    private final List<AccessCondition> conditions = new ArrayList<>();

    /** 회원의 이름이나 활동명. 가려서 적는다 */
    public AccessConditions name(String label, String keyword) {
        return add(label, keyword, KeywordMask::name);
    }

    /** 이메일. 가려서 적는다 */
    public AccessConditions email(String label, String keyword) {
        return add(label, keyword, KeywordMask::email);
    }

    /** 연락처. 가려서 적는다 */
    public AccessConditions phone(String label, String keyword) {
        return add(label, keyword, KeywordMask::phone);
    }

    /** 회원의 개인정보가 아닌 조건. 그대로 적는다 */
    public AccessConditions plain(String label, Object value) {
        return add(label, value == null ? null : value.toString(), String::strip);
    }

    private AccessConditions add(String label, String value, UnaryOperator<String> written) {
        if (value != null && !value.isBlank()) {
            conditions.add(new AccessCondition(label, written.apply(value)));
        }
        return this;
    }

    public List<AccessCondition> toList() {
        return List.copyOf(conditions);
    }
}
