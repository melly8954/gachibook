package com.gachibook.member.account;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.DynamicUpdate;

/** 회원 (004 data-model 1장). 삭제한 회원은 이메일, 비밀번호, 이름, 연락처가 비어 있다 */
@Entity
@DynamicUpdate
public class Member extends MutableEntity {

    /** 이메일 유일 제약의 이름 */
    public static final String EMAIL_UNIQUE = "member_email_unique";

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

    public int getSessionEpoch() {
        return sessionEpoch;
    }
}
