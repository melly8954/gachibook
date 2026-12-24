package com.gachibook.operator.account;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.persistence.MutableEntity;
import com.gachibook.common.security.Role;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.hibernate.annotations.DynamicUpdate;

/**
 * 운영자 계정 (002 data-model 1장)
 *
 * <p>바뀐 열만 저장한다. 모든 열을 저장하면 그 사이의 로그인이 적은 OTP 시간 칸을 옛 값으로 덮어, 이미 쓴 코드가 다시 통할 수 있다.
 */
@Entity
@DynamicUpdate
public class OperatorAccount extends MutableEntity {

    @Column(nullable = false, length = 50)
    private String name;

    @Column(nullable = false, updatable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false)
    private boolean passwordChangeRequired;

    private Instant tempPasswordExpiresAt;

    @Column(nullable = false)
    private boolean roleSuperAdmin;

    @Column(nullable = false)
    private boolean roleOperations;

    @Column(nullable = false)
    private boolean roleContent;

    @Column(nullable = false)
    private boolean active;

    private byte[] otpSecret;

    private Long otpLastUsedStep;

    @Column(nullable = false)
    private int sessionEpoch;

    private Instant lastLoginAt;

    protected OperatorAccount() {
    }

    /** 임시 비밀번호를 가진 새 계정 */
    public OperatorAccount(String name, String email, Set<Role> roles, String tempPasswordHash,
            Instant tempPasswordExpiresAt) {
        this.name = name;
        this.email = LoginEmail.normalize(email);
        this.active = true;
        assignRoles(roles);
        assignTempPassword(tempPasswordHash, tempPasswordExpiresAt);
    }

    // 002 FR-001: 역할은 하나 이상이고 최고 관리자는 다른 역할과 함께 가질 수 없음
    private void assignRoles(Set<Role> roles) {
        boolean superAdmin = roles.contains(Role.SUPER_ADMIN);
        boolean onlyOperators = Set.of(Role.SUPER_ADMIN, Role.OPERATIONS, Role.CONTENT).containsAll(roles);
        if (roles.isEmpty() || !onlyOperators || superAdmin && roles.size() > 1) {
            throw new IllegalArgumentException("운영자가 가질 수 없는 역할 조합: " + roles);
        }
        this.roleSuperAdmin = superAdmin;
        this.roleOperations = roles.contains(Role.OPERATIONS);
        this.roleContent = roles.contains(Role.CONTENT);
    }

    private void assignTempPassword(String hash, Instant expiresAt) {
        this.passwordHash = hash;
        this.passwordChangeRequired = true;
        this.tempPasswordExpiresAt = expiresAt;
    }

    /** 임시 비밀번호로 초기화. 그 운영자의 로그인을 모두 끝낸다 */
    public void resetPassword(String tempPasswordHash, Instant expiresAt) {
        assignTempPassword(tempPasswordHash, expiresAt);
        endSessions();
    }

    /** 본인의 비밀번호 변경. 그 운영자의 로그인을 모두 끝내므로 지금 로그인은 부르는 쪽이 새 번호로 맞춘다 */
    public void changePassword(String hash) {
        this.passwordHash = hash;
        this.passwordChangeRequired = false;
        this.tempPasswordExpiresAt = null;
        endSessions();
    }

    // 로그인 기록을 지우지 않고 세대 번호를 바꾸는 이유는 002 research R4
    private void endSessions() {
        this.sessionEpoch++;
    }

    /** OTP 등록. 등록할 때 쓴 코드도 다시 쓸 수 없게 시간 칸을 함께 남긴다 */
    public void enrollOtp(byte[] encryptedSecret, long usedStep) {
        this.otpSecret = encryptedSecret;
        this.otpLastUsedStep = usedStep;
    }

    public boolean isTempPasswordExpired(Instant now) {
        return passwordChangeRequired && !now.isBefore(tempPasswordExpiresAt);
    }

    public boolean isOtpEnrolled() {
        return otpSecret != null;
    }

    public List<Role> getRoles() {
        List<Role> roles = new ArrayList<>();
        if (roleSuperAdmin) {
            roles.add(Role.SUPER_ADMIN);
        }
        if (roleOperations) {
            roles.add(Role.OPERATIONS);
        }
        if (roleContent) {
            roles.add(Role.CONTENT);
        }
        return List.copyOf(roles);
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isPasswordChangeRequired() {
        return passwordChangeRequired;
    }

    public boolean isActive() {
        return active;
    }

    public byte[] getOtpSecret() {
        return otpSecret;
    }

    public Long getOtpLastUsedStep() {
        return otpLastUsedStep;
    }

    public int getSessionEpoch() {
        return sessionEpoch;
    }
}
