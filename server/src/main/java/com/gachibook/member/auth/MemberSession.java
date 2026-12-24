package com.gachibook.member.auth;

import com.gachibook.member.account.Member;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/** 회원의 로그인 기록 (004 data-model 2장). 마지막 사용 시각은 갱신 쿼리로만 바꾼다 */
@Entity
public class MemberSession implements Persistable<UUID> {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private long memberId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 12)
    private SessionKind kind;

    @Column(nullable = false, updatable = false, unique = true)
    private byte[] refreshTokenHash;

    @Column(nullable = false)
    private int sessionEpoch;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false, updatable = false)
    private Instant lastUsedAt;

    // ID를 직접 정하므로 알려 주지 않으면 저장할 때마다 먼저 조회함
    @Transient
    private boolean stored;

    protected MemberSession() {
    }

    /** @param member 비밀번호를 확인할 때 읽은 회원. 그 뒤에 비밀번호가 바뀌면 이 기록은 쓸 수 없다 (004 research R3) */
    MemberSession(Member member, SessionKind kind, byte[] refreshTokenHash, Instant now) {
        this.id = UUID.randomUUID();
        this.memberId = member.getId();
        this.kind = kind;
        this.refreshTokenHash = refreshTokenHash;
        this.sessionEpoch = member.getSessionEpoch();
        this.createdAt = now;
        this.lastUsedAt = now;
    }

    // 유효 조건은 004 data-model 2장
    boolean isValid(Member member, Instant now) {
        return member.isActive() && member.getSessionEpoch() == sessionEpoch && !kind.isExpired(lastUsedAt, now);
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public UUID getId() {
        return id;
    }

    long getMemberId() {
        return memberId;
    }

    SessionKind getKind() {
        return kind;
    }

    Instant getLastUsedAt() {
        return lastUsedAt;
    }
}
