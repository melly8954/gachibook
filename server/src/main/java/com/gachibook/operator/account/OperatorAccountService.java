package com.gachibook.operator.account;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChange;
import com.gachibook.audit.action.AuditChanges;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.action.AuditValues;
import com.gachibook.common.export.StatusName;
import com.gachibook.common.export.ValueName;
import com.gachibook.common.login.TemporaryPasswordGenerator;
import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.Role;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 최고 관리자의 운영자 계정 관리 (002 FR-002, FR-005, FR-006)
 *
 * <p>{@code requesterId}는 요청한 최고 관리자다. 작업 기록은 각 처리와 같은 트랜잭션에서 남긴다(012 FR-006).
 */
@Service
@Transactional
public class OperatorAccountService {

    /** 임시 비밀번호의 사용 기한 (002 FR-002) */
    public static final Duration TEMP_PASSWORD_LIFETIME = Duration.ofHours(24);
    // PostgreSQL이 unique 열에 붙이는 이름
    private static final String EMAIL_UNIQUE = "operator_account_email_key";

    /** 이미 처리된 요청에 알려 주는 지금 상태 (operator-api 3장) */
    private enum Status {
        ACTIVE, INACTIVE, OTP_NOT_ENROLLED
    }

    private final OperatorAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final ActionRecorder audit;
    private final Clock clock;

    public OperatorAccountService(OperatorAccountRepository accounts, PasswordEncoder passwords, ActionRecorder audit,
            Clock clock) {
        this.accounts = accounts;
        this.passwords = passwords;
        this.audit = audit;
        this.clock = clock;
    }

    /** 상세 조회 */
    @Transactional(readOnly = true)
    public OperatorDetail get(long id, long requesterId) {
        return OperatorDetail.of(find(id), requesterId);
    }

    /** 만들기. 임시 비밀번호는 돌려주는 값에서만 볼 수 있다 */
    public TempPassword create(OperatorCreateForm form, long requesterId) {
        requireAllowed(form.roles());
        if (accounts.existsByEmail(form.email())) {
            throw emailDuplicated();
        }
        String tempPassword = TemporaryPasswordGenerator.generate();
        Instant expiresAt = clock.instant().plus(TEMP_PASSWORD_LIFETIME);
        OperatorAccount account = new OperatorAccount(form.name(), form.email(), form.roles(),
                passwords.encode(tempPassword), expiresAt);
        try {
            accounts.saveAndFlush(account);
        } catch (DataIntegrityViolationException e) {
            // 앞의 확인과 저장 사이에 같은 이메일이 먼저 저장된 경우
            throw ConstraintViolations.isViolationOf(e, EMAIL_UNIQUE) ? emailDuplicated() : e;
        }
        audit.record(requesterId, AuditAction.OPERATOR_CREATED, target(account, account.getName()),
                AuditChanges.created(new AuditValues().add("이름", account.getName()).add("이메일", account.getEmail())
                        .add("역할", names(account.getRoles()))));
        return new TempPassword(account.getId(), tempPassword, expiresAt);
    }

    /** 이름과 역할 수정 */
    public OperatorDetail update(long id, OperatorUpdateForm form, long requesterId) {
        requireAllowed(form.roles());
        lockAsSuperAdmin(requesterId);
        OperatorAccount account = find(id);
        VersionCheck.requireSame(account, form.version());
        if (!form.roles().equals(Set.copyOf(account.getRoles()))) {
            denySelf(id, requesterId);
        }
        // 자기 이름을 고칠 때도 처리할 때의 이름이 남게 고치기 전에 기록 (012 FR-009)
        audit.record(requesterId, AuditAction.OPERATOR_UPDATED, target(account, form.name()),
                AuditChanges.between(editable(account.getName(), account.getRoles()),
                        editable(form.name(), form.roles())));
        account.update(form.name(), form.roles());
        return saved(account, requesterId);
    }

    /** 비밀번호 초기화. 자기 비밀번호는 현재 비밀번호를 확인하는 내 계정(A-03)에서만 바꾼다 */
    public TempPassword resetPassword(long id, long requesterId) {
        denySelf(id, requesterId);
        OperatorAccount account = find(id);
        String tempPassword = TemporaryPasswordGenerator.generate();
        Instant expiresAt = clock.instant().plus(TEMP_PASSWORD_LIFETIME);
        account.resetPassword(passwords.encode(tempPassword), expiresAt);
        audit.record(requesterId, AuditAction.OPERATOR_PASSWORD_RESET, target(account, account.getName()),
                AuditChanges.secret("비밀번호"));
        return new TempPassword(id, tempPassword, expiresAt);
    }

    /** OTP 등록 초기화 */
    public OperatorDetail resetOtp(long id, long requesterId) {
        denySelf(id, requesterId);
        OperatorAccount account = find(id);
        if (!account.isOtpEnrolled()) {
            throw new AlreadyProcessedException(Status.OTP_NOT_ENROLLED);
        }
        account.resetOtp();
        audit.record(requesterId, AuditAction.OPERATOR_OTP_RESET, target(account, account.getName()),
                AuditChanges.secret("OTP"));
        return saved(account, requesterId);
    }

    /** 비활성화 */
    public OperatorDetail deactivate(long id, long requesterId) {
        denySelf(id, requesterId);
        lockAsSuperAdmin(requesterId);
        OperatorAccount account = find(id);
        if (!account.isActive()) {
            throw new AlreadyProcessedException(Status.INACTIVE);
        }
        account.deactivate();
        recordActive(account, AuditAction.OPERATOR_DEACTIVATED, requesterId);
        return saved(account, requesterId);
    }

    /** 재활성화 */
    public OperatorDetail activate(long id, long requesterId) {
        OperatorAccount account = find(id);
        if (account.isActive()) {
            throw new AlreadyProcessedException(Status.ACTIVE);
        }
        account.activate();
        recordActive(account, AuditAction.OPERATOR_ACTIVATED, requesterId);
        return saved(account, requesterId);
    }

    private void recordActive(OperatorAccount account, AuditAction action, long requesterId) {
        audit.record(requesterId, action, target(account, account.getName()), List.of(new AuditChange("상태",
                StatusName.ofOperator(!account.isActive()), StatusName.ofOperator(account.isActive()))));
    }

    private static AuditTarget target(OperatorAccount account, String name) {
        return AuditTarget.of(account.getId(), name + " (" + account.getEmail() + ")");
    }

    private static AuditValues editable(String name, Collection<Role> roles) {
        return new AuditValues().add("이름", name).add("역할", names(roles));
    }

    // 화면처럼 정해진 순서로 적어, 순서만 다른 역할이 바뀐 것으로 남지 않게 함
    private static String names(Collection<Role> roles) {
        return roles.stream().sorted().map(ValueName::ofRole).collect(Collectors.joining(", "));
    }

    // 002 research R5: 두 최고 관리자가 동시에 서로를 내려 모두 사라지는 것을 막음.
    // 잠그기 전에 읽은 계정은 옛 값일 수 있으므로 다른 계정을 읽기 전에 부른다
    private void lockAsSuperAdmin(long requesterId) {
        if (accounts.lockActiveSuperAdmins().stream().noneMatch(admin -> admin.getId() == requesterId)) {
            throw new BusinessException(ErrorCode.FORBIDDEN);
        }
    }

    private static void denySelf(long id, long requesterId) {
        if (id == requesterId) {
            throw new BusinessException(ErrorCode.OPERATOR_SELF_CHANGE_DENIED);
        }
    }

    private OperatorAccount find(long id) {
        return accounts.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }

    // 응답에 올라간 버전을 담기 위해 먼저 저장
    private OperatorDetail saved(OperatorAccount account, long requesterId) {
        accounts.flush();
        return OperatorDetail.of(account, requesterId);
    }

    private static void requireAllowed(Set<Role> roles) {
        if (!OperatorAccount.isAllowed(roles)) {
            throw invalid("roles", "최고 관리자만 고르거나, 운영 담당과 콘텐츠 담당 중 하나 이상을 골라 주십시오.");
        }
    }

    private static BusinessException emailDuplicated() {
        return invalid("email", "이미 쓰고 있는 이메일입니다. 다른 이메일을 입력해 주십시오.");
    }

    private static BusinessException invalid(String field, String message) {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError(field, message)));
    }
}
