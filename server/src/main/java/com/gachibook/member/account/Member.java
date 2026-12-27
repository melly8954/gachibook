package com.gachibook.member.account;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Duration;
import java.time.Instant;
import org.hibernate.annotations.DynamicUpdate;

/** 회원 (004 data-model 1장). 삭제한 회원은 이메일, 비밀번호, 이름, 연락처가 비어 있다 */
@Entity
@DynamicUpdate
public class Member extends MutableEntity {

    /** 이메일 유일 제약의 이름 */
    public static final String EMAIL_UNIQUE = "member_email_unique";

    // 004 FR-004: 탈퇴하고 7일이 지나면 개인정보 삭제
    private static final Duration GRACE_PERIOD = Duration.ofDays(7);

    @Column(length = LoginEmail.MAX_LENGTH)
    private String email;

    @Column(length = 100)
    private String passwordHash;

    @Column(length = MemberName.MAX_LENGTH)
    private String name;

    @Column(length = 11)
    private String phone;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private MemberStatus status;

    private Instant withdrawnAt;

    private Instant deletionScheduledAt;

    private Instant deletedAt;

    @Column(nullable = false)
    private int sessionEpoch;

    protected Member() {
    }

    /** 새 회원. 이메일, 이름, 연락처는 저장하는 형태로 바꿔 넣는다 */
    public Member(String email, String passwordHash, String name, String phone) {
        this.email = LoginEmail.normalize(email);
        this.passwordHash = passwordHash;
        this.name = MemberName.normalize(name);
        this.phone = PhoneNumber.normalize(phone);
        this.status = MemberStatus.ACTIVE;
    }

    public boolean isActive() {
        return status == MemberStatus.ACTIVE;
    }

    /**
     * 활성이거나 아직 철회할 수 있는 회원인지 여부
     *
     * <p>삭제 예정 시각이 지난 회원은 예약 작업이 지우기 전이어도 없는 계정으로 다룬다(004 research R8).
     */
    public boolean exists(Instant now) {
        return isActive() || status == MemberStatus.WITHDRAWING && now.isBefore(deletionScheduledAt);
    }

    /** 이름과 연락처 수정. 저장하는 형태로 바꿔 넣는다 */
    void update(String name, String phone) {
        this.name = MemberName.normalize(name);
        this.phone = PhoneNumber.normalize(phone);
    }

    /** 비밀번호 저장. 지금까지의 로그인은 모두 쓸 수 없게 된다 */
    public void changePassword(String passwordHash) {
        this.passwordHash = passwordHash;
        this.sessionEpoch++;
    }

    public static Instant deletionTimeFor(Instant withdrawnAt) {
        return withdrawnAt.plus(GRACE_PERIOD);
    }

    /** 탈퇴 유예 시작. 지금까지의 로그인은 모두 쓸 수 없게 된다 */
    public void withdraw(Instant now) {
        this.status = MemberStatus.WITHDRAWING;
        this.withdrawnAt = now;
        this.deletionScheduledAt = deletionTimeFor(now);
        this.sessionEpoch++;
    }

    /** 탈퇴 철회. 활성 회원이면 바뀌는 것이 없다 */
    public void cancelWithdrawal() {
        this.status = MemberStatus.ACTIVE;
        this.withdrawnAt = null;
        this.deletionScheduledAt = null;
    }

    /** 개인정보 비우기. 다른 기록이 가리키는 회원 번호와 시각만 남긴다 */
    public void erase(Instant now) {
        this.status = MemberStatus.DELETED;
        this.deletedAt = now;
        this.email = null;
        this.passwordHash = null;
        this.name = null;
        this.phone = null;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getName() {
        return name;
    }

    public String getPhone() {
        return phone;
    }

    public MemberStatus getStatus() {
        return status;
    }

    /** 탈퇴를 신청한 시각. 활성 회원이면 null */
    public Instant getWithdrawnAt() {
        return withdrawnAt;
    }

    /** 삭제 예정 시각. 활성 회원이면 null */
    public Instant getDeletionScheduledAt() {
        return deletionScheduledAt;
    }

    public int getSessionEpoch() {
        return sessionEpoch;
    }
}
