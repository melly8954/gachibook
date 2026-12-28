package com.gachibook.audit.purge;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 탈퇴한 회원의 정보가 들어갈 수 있는 기록의 글을 비우는 곳 (012 FR-009, research R5) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class AuditEraser {

    private final JdbcClient jdbc;

    public AuditEraser(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * 그 회원에 관한 작업 기록의 사유와 전후 값 비우기. 회원을 지운 상태로 DB에 반영한 뒤에만 DB가 허용한다
     *
     * @return 비운 글이 있는지 여부
     */
    public boolean erase(long memberId) {
        return jdbc.sql("""
                update audit_log set reason = null, changes = null
                 where member_id = ? and (reason is not null or changes is not null)""").param(memberId)
                .update() > 0;
    }
}
