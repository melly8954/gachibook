package com.gachibook.member.auth;

import com.gachibook.common.login.SecretTokens;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 회원 로그인 기록의 시작, 확인, 종료 (004 research R1) */
@Service
@Transactional
public class MemberSessionService {

    // 요청마다 DB에 쓰지 않기 위한 간격
    private static final Duration USE_RECORD_INTERVAL = Duration.ofHours(1);

    /** 유효한 로그인. 응답에 담을 갱신 토큰의 원래 값을 함께 가진다 */
    public record Login(long memberId, UUID sessionId, SessionKind kind, String refreshToken) {

        // 토큰이 로그에 남지 않게 함
        @Override
        public String toString() {
            return "Login[memberId=" + memberId + "]";
        }
    }

    private final MemberSessionRepository sessions;
    private final MemberRepository members;
    private final Clock clock;

    public MemberSessionService(MemberSessionRepository sessions, MemberRepository members, Clock clock) {
        this.sessions = sessions;
        this.members = members;
        this.clock = clock;
    }

    /**
     * 새 로그인 시작
     *
     * @param previousToken 같은 브라우저에 남아 있던 갱신 토큰. 그 로그인은 끝낸다. 없으면 null
     */
    public Login start(Member member, SessionKind kind, String previousToken) {
        end(previousToken);
        String token = SecretTokens.generate();
        MemberSession session = sessions.save(new MemberSession(member, kind, SecretTokens.hash(token), clock.instant()));
        return new Login(member.getId(), session.getId(), kind, token);
    }

    /**
     * 갱신 토큰으로 로그인 확인. 유효하지 않으면 401 예외를 던진다
     *
     * @param background 화면을 쓰지 않고 연결만 이어 가는 갱신이면 true. 사용 시각을 남기지 않아 로그인이 연장되지 않는다 (009 research R9)
     */
    Login refresh(String refreshToken, boolean background) {
        return Optional.ofNullable(refreshToken)
                .flatMap(token -> sessions.findByRefreshTokenHash(SecretTokens.hash(token)))
                .filter(session -> background ? isValid(session) : use(session))
                .map(session -> new Login(session.getMemberId(), session.getId(), session.getKind(), refreshToken))
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }

    /**
     * 접근 토큰이 가리키는 로그인 확인
     *
     * @param background 사용 시각을 남기지 않을 요청이면 true
     */
    public boolean authenticate(UUID sessionId, long memberId, boolean background) {
        return sessions.findById(sessionId).filter(session -> session.getMemberId() == memberId)
                .filter(session -> background ? isValid(session) : use(session)).isPresent();
    }

    /** 아직 유효한 로그인과 그 회원의 번호. 사용 시각은 남기지 않는다 (009 research R5, R9) */
    @Transactional(readOnly = true)
    public Map<UUID, Long> findValid(Collection<UUID> sessionIds) {
        if (sessionIds.isEmpty()) {
            return Map.of();
        }
        Instant now = clock.instant();
        return sessions.findWithMembers(sessionIds).stream()
                .filter(owner -> owner.session().isValid(owner.member(), now))
                .collect(Collectors.toMap(owner -> owner.session().getId(), owner -> owner.member().getId()));
    }

    /** 로그인 기록을 잠그고 종류를 읽기. 그 사이 끝났으면 401 예외를 던진다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public SessionKind lock(UUID sessionId) {
        return sessions.findByIdForUpdate(sessionId).map(MemberSession::getKind)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
    }

    private boolean isValid(MemberSession session) {
        return members.findById(session.getMemberId()).filter(member -> session.isValid(member, clock.instant()))
                .isPresent();
    }

    // 유효하면 사용 시각을 남김
    private boolean use(MemberSession session) {
        boolean valid = isValid(session);
        Instant now = clock.instant();
        if (valid && !now.isBefore(session.getLastUsedAt().plus(USE_RECORD_INTERVAL))) {
            sessions.recordUse(session.getId(), now);
        }
        return valid;
    }

    /**
     * 비밀번호를 바꾼 로그인만 남기고 그 회원의 나머지 로그인 끝내기
     *
     * @param member 비밀번호를 바꿔 세대 번호가 1 오른 회원
     */
    public void keepOnly(UUID sessionId, Member member) {
        int current = member.getSessionEpoch();
        // 확인한 뒤 다른 기기가 먼저 끝낸 로그인을 되살리지 않음
        if (sessions.moveToEpoch(sessionId, member.getId(), current - 1, current) == 0) {
            throw new BusinessException(ErrorCode.UNAUTHENTICATED);
        }
        sessions.deleteOthers(member.getId(), sessionId);
    }

    /**
     * 회원의 모든 로그인 끝내기. 세대 번호도 함께 올려야 겹친 로그인이 살아남지 않는다 (004 research R3)
     *
     * @return 지운 로그인 기록이 있는지 여부
     */
    public boolean endAll(long memberId) {
        return sessions.deleteByMemberId(memberId) > 0;
    }

    /** 이미 쓸 수 없는 로그인 기록 정리 */
    public void deleteEnded() {
        Instant now = clock.instant();
        sessions.deleteEnded(now.minus(SessionKind.WEB.idleTimeout()),
                now.minus(SessionKind.WEB_REMEMBER.idleTimeout()));
    }

    /** 로그아웃. 로그인하지 않았어도 오류가 아니다 */
    public void end(String refreshToken) {
        if (refreshToken != null) {
            sessions.deleteByRefreshTokenHash(SecretTokens.hash(refreshToken));
        }
    }
}
