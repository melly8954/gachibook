package com.gachibook.operator.bootstrap;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.PasswordPolicy;
import com.gachibook.common.security.Role;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 서버가 뜰 때 최초 최고 관리자를 만드는 처리 (002 research R9)
 *
 * <p>예외를 던지면 서버가 뜨지 않는다. 이메일과 비밀번호는 로그와 오류 문장에 남기지 않는다.
 */
@Component
@EnableConfigurationProperties(BootstrapAdminProperties.class)
public class BootstrapAdminRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private static final Duration PASSWORD_LIFETIME = Duration.ofHours(24);
    private static final int MAX_NAME_LENGTH = 50;

    private final BootstrapAdminProperties admin;
    private final OperatorAccountRepository accounts;
    private final PasswordEncoder passwords;
    private final Clock clock;
    private final TransactionTemplate transaction;

    public BootstrapAdminRunner(BootstrapAdminProperties admin, OperatorAccountRepository accounts,
            PasswordEncoder passwords, Clock clock, TransactionTemplate transaction) {
        this.admin = admin;
        this.accounts = accounts;
        this.passwords = passwords;
        this.clock = clock;
        this.transaction = transaction;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (admin.isComplete()) {
            transaction.executeWithoutResult(tx -> createOrRenew());
        }
    }

    private void createOrRenew() {
        long count = accounts.count();
        if (count == 0) {
            validate();
            accounts.save(new OperatorAccount(admin.name().strip(), admin.email(), Set.of(Role.SUPER_ADMIN),
                    passwords.encode(admin.password()), passwordExpiry()));
            log.info("최초 최고 관리자를 만듦");
        } else if (count == 1) {
            renewUnused(accounts.findAll().getFirst());
        }
    }

    // 기한 안에 처음 로그인하지 못한 최초 계정만 다시 쓸 수 있게 함
    private void renewUnused(OperatorAccount only) {
        if (!only.isTempPasswordExpired(clock.instant())) {
            return;
        }
        if (!only.getEmail().equals(LoginEmail.normalize(admin.email()))) {
            log.warn("BOOTSTRAP_ADMIN_EMAIL이 기존 최초 계정의 이메일과 달라 임시 비밀번호를 새로 적지 않음");
            return;
        }
        validate();
        only.resetPassword(passwords.encode(admin.password()), passwordExpiry());
        log.info("기한이 지난 최초 최고 관리자의 임시 비밀번호를 새로 적음");
    }

    private Instant passwordExpiry() {
        return clock.instant().plus(PASSWORD_LIFETIME);
    }

    private void validate() {
        String email = LoginEmail.normalize(admin.email());
        if (email.length() > LoginEmail.MAX_LENGTH || !email.matches("[^@\\s]+@[^@\\s]+")) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_EMAIL이 이메일 형식이 아님");
        }
        if (admin.name().strip().length() > MAX_NAME_LENGTH) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_NAME은 50자 이하여야 함");
        }
        List<PasswordPolicy.Violation> violations = PasswordPolicy.check(admin.password());
        if (!violations.isEmpty()) {
            throw new IllegalStateException("BOOTSTRAP_ADMIN_PASSWORD가 비밀번호 규칙에 맞지 않음: " + violations);
        }
    }
}
