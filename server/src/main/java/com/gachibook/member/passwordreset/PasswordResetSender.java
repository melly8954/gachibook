package com.gachibook.member.passwordreset;

import com.gachibook.common.login.SecretTokens;
import com.gachibook.common.mail.MailSendException;
import com.gachibook.common.mail.MailSender;
import com.gachibook.member.account.MemberRepository;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 요청에 응답한 뒤에 재설정 메일을 보내는 도구 (004 research R5)
 *
 * <p>로그에는 이메일과 링크를 남기지 않는다(012 FR-005).
 */
@Component
class PasswordResetSender {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetSender.class);

    // 메일 서버가 느릴 때 스레드와 메모리를 끝없이 쓰지 않기 위한 한도
    private static final int THREADS = 4;
    private static final int WAITING = 200;
    // 메일 한 통의 연결과 응답을 기다리는 시간보다 길게 둠
    private static final int SHUTDOWN_WAIT_SECONDS = 15;

    private final PasswordResetRepository resets;
    private final MemberRepository members;
    private final MailSender mails;
    private final TransactionTemplate transaction;
    private final Clock clock;
    private final String webBaseUrl;
    private final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

    PasswordResetSender(PasswordResetRepository resets, MemberRepository members, MailSender mails,
            TransactionTemplate transaction, Clock clock, @Value("${gachibook.web-base-url}") String webBaseUrl) {
        this.resets = resets;
        this.members = members;
        this.mails = mails;
        this.transaction = transaction;
        this.clock = clock;
        this.webBaseUrl = webBaseUrl;
        executor.setThreadNamePrefix("password-reset-");
        executor.setCorePoolSize(THREADS);
        executor.setMaxPoolSize(THREADS);
        executor.setQueueCapacity(WAITING);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(SHUTDOWN_WAIT_SECONDS);
        executor.initialize();
    }

    /** @param email 저장 형태로 바꾼 이메일. 가입하지 않은 이메일이면 아무것도 보내지 않는다 */
    void sendLater(String email) {
        try {
            executor.execute(() -> send(email));
        } catch (TaskRejectedException e) {
            log.warn("밀린 요청이 많아 비밀번호 재설정 메일 요청을 버림");
        }
    }

    private void send(String email) {
        try {
            // 메일 서버를 기다리는 동안 DB 연결을 붙잡지 않게 링크를 저장한 뒤에 보냄
            Optional<String> token = transaction.execute(status -> createToken(email));
            token.ifPresent(value -> mails.send(PasswordResetMail.of(email, webBaseUrl, value)));
        } catch (MailSendException e) {
            log.warn("비밀번호 재설정 메일을 보내지 못함", e);
        } catch (RuntimeException e) {
            // DB 오류의 문장에는 이메일이 들어 있을 수 있어 종류만 남김
            log.error("비밀번호 재설정 메일을 준비하지 못함: {}", e.getClass().getName());
        }
    }

    private Optional<String> createToken(String email) {
        return members.findByEmailForUpdate(email).filter(member -> member.exists(clock.instant())).map(member -> {
            String token = SecretTokens.generate();
            Instant expiresAt = clock.instant().plus(PasswordReset.LIFETIME);
            resets.replace(member.getId(), SecretTokens.hash(token), expiresAt);
            return token;
        });
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
