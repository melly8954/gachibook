package com.gachibook.operator.auth;

import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 운영자 로그인 기록의 시작, 확인, 종료 (002 research R2~R4) */
@Service
@Transactional
public class OperatorSessionService {

    private static final int REFRESH_TOKEN_BYTES = 32;
    // 요청마다 DB에 쓰지 않기 위한 간격
    private static final Duration USE_RECORD_INTERVAL = Duration.ofMinutes(1);

    /** 유효한 로그인 */
    record Login(OperatorAccount account, OperatorSession session) {

        LoginStage stage() {
            return session.stageOf(account);
        }
    }

    /** 새 로그인. 갱신 토큰의 원래 값은 이때만 알 수 있다 */
    record StartedLogin(Login login, String refreshToken) {
    }

    private final OperatorSessionRepository sessions;
    private final OperatorAccountRepository accounts;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public OperatorSessionService(OperatorSessionRepository sessions, OperatorAccountRepository accounts, Clock clock) {
        this.sessions = sessions;
        this.accounts = accounts;
        this.clock = clock;
    }

    StartedLogin start(OperatorAccount account) {
        byte[] token = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(token);
        String refreshToken = Base64.getUrlEncoder().withoutPadding().encodeToString(token);
        OperatorSession session = sessions.save(new OperatorSession(account, hash(refreshToken), clock.instant()));
        return new StartedLogin(new Login(account, session), refreshToken);
    }

    /** 갱신 토큰으로 로그인 확인. 유효하지 않으면 401 예외를 던진다 */
    Login require(String refreshToken) {
        return Optional.ofNullable(refreshToken)
                .flatMap(token -> sessions.findByRefreshTokenHash(hash(token)))
                .flatMap(this::validate)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }

    /** 지금 할 일이 맞는지까지 확인. 다르면 지금 단계를 알려 준다 */
    Login require(String refreshToken, LoginStage stage) {
        Login login = require(refreshToken);
        if (login.stage() != stage) {
            throw new AlreadyProcessedException(login.stage());
        }
        return login;
    }

    /** 로그인을 마친 요청의 확인. ID가 유효하지 않으면 401 예외를 던진다 */
    Login requireActive(UUID sessionId) {
        return findActive(sessionId).orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }

    /**
     * 접근 토큰이 가리키는 로그인 확인. 로그인을 마치지 않았으면 유효하지 않은 것으로 본다
     *
     * @param use 관리자 기능을 쓴 요청인지 여부. 자동 로그아웃 시각을 늦춘다
     */
    public boolean authenticate(UUID sessionId, long operatorId, boolean use) {
        Optional<Login> login = findActive(sessionId).filter(found -> found.account().getId() == operatorId);
        if (use) {
            Instant now = clock.instant();
            login.map(Login::session)
                    .filter(session -> !now.isBefore(session.getLastUsedAt().plus(USE_RECORD_INTERVAL)))
                    .ifPresent(session -> sessions.recordUse(session.getId(), now));
        }
        return login.isPresent();
    }

    private Optional<Login> findActive(UUID sessionId) {
        return sessions.findById(sessionId).flatMap(this::validate)
                .filter(login -> login.stage() == LoginStage.ACTIVE);
    }

    private Optional<Login> validate(OperatorSession session) {
        return accounts.findById(session.getOperatorId())
                .filter(account -> session.isValid(account, clock.instant()))
                .map(account -> new Login(account, session));
    }

    /** 로그아웃. 로그인하지 않았어도 오류가 아니다 */
    public void end(String refreshToken) {
        if (refreshToken != null) {
            sessions.deleteByRefreshTokenHash(hash(refreshToken));
        }
    }

    /** 최대 시간이 지난 로그인 기록 정리 (002 research R10) */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void deleteExpired() {
        sessions.deleteExpired(clock.instant());
    }

    // 갱신 토큰은 짐작할 수 없는 256비트라 느린 해시가 필요 없음
    private static byte[] hash(String token) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
