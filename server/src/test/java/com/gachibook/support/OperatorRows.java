package com.gachibook.support;

import org.springframework.jdbc.core.JdbcTemplate;

/**
 * 가짜로 로그인하는 운영자의 계정 행
 *
 * <p>작업 기록이 처리한 운영자의 이름과 이메일을 계정에서 읽으므로(012 FR-009), 번호만 있는 운영자로는 관리 작업을 할 수 없다.
 */
public final class OperatorRows {

    private OperatorRows() {
    }

    /** 그 번호의 계정이 없으면 만듦 */
    public static void create(JdbcTemplate jdbc, long... ids) {
        for (long id : ids) {
            jdbc.update("""
                    insert into operator_account (id, name, email, password_hash, password_change_required,
                                                  role_super_admin, role_operations, role_content, active,
                                                  session_epoch, version, created_at, updated_at)
                    overriding system value
                    values (?, '김운영', ?, 'hash', false, false, false, true, true, 0, 0, now(), now())
                    on conflict (id) do nothing""", id, "fake" + id + "@gachibook.example");
        }
    }
}
