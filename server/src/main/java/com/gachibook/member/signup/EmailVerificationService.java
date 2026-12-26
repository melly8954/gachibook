package com.gachibook.member.signup;

import com.gachibook.common.login.LocalFixedCode;
import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.login.SecretTokens;
import com.gachibook.common.mail.MailSendException;
import com.gachibook.common.mail.MailSender;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.withdrawal.MemberPurgeService;
import com.gachibook.member.signup.MailSendLimiter.Reservation;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 가입하려는 이메일의 인증 (004 FR-001, research R4) */
@Service
public class EmailVerificationService {

    private static final int CODE_BOUND = 1_000_000;

    private final EmailVerificationRepository verifications;
    private final MemberRepository members;
    private final MemberPurgeService purges;
    private final MailSendLimiter limiter;
    private final MailSender mails;
    private final PasswordEncoder encoder;
    private final LocalFixedCode fixedCode;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public EmailVerificationService(EmailVerificationRepository verifications, MemberRepository members,
            MemberPurgeService purges, MailSendLimiter limiter, MailSender mails, PasswordEncoder encoder,
            LocalFixedCode fixedCode, Clock clock) {
        this.verifications = verifications;
        this.members = members;
        this.purges = purges;
        this.limiter = limiter;
        this.mails = mails;
        this.encoder = encoder;
        this.fixedCode = fixedCode;
        this.clock = clock;
    }

    /**
     * 인증 코드 보내기. 가입 여부와 관계없이 똑같이 처리한다
     *
     * <p>메일 서버를 기다리는 동안 DB 연결을 붙잡지 않게 트랜잭션으로 묶지 않는다.
     *
     * @return 다시 받을 수 있을 때까지 남은 시간(초)
     */
    long sendCode(String rawEmail) {
        String email = LoginEmail.normalize(rawEmail);
        Reservation reservation = limiter.reserve(MailPurpose.SIGNUP, email);
        String code = fixedCode.orElse(() -> "%06d".formatted(random.nextInt(CODE_BOUND)));
        // 응답이 늦어 실패로 본 메일이 도착해도 쓸 수 있게 보내기 전에 저장
        verifications.replaceCode(email, encoder.encode(code), clock.instant().plus(EmailVerification.CODE_LIFETIME));
        try {
            mails.send(SignupMail.of(email, code));
        } catch (MailSendException e) {
            limiter.release(reservation);
            throw e;
        }
        return reservation.nextAfterSeconds();
    }

    /**
     * 코드 확인. 거절해도 틀린 횟수는 저장한다
     *
     * @return 가입할 때 함께 보낼 확인 토큰
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public String verify(String rawEmail, String code) {
        String email = LoginEmail.normalize(rawEmail);
        EmailVerification verification = verifications.findForUpdate(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.SIGNUP_CODE_INVALID));
        Instant now = clock.instant();
        if (!verification.acceptsCode(now)) {
            throw new BusinessException(ErrorCode.SIGNUP_CODE_INVALID);
        }
        if (!encoder.matches(code, verification.getCodeHash())) {
            verification.recordFailure();
            throw new BusinessException(ErrorCode.SIGNUP_CODE_INVALID);
        }
        // 이메일의 주인이 맞는 것을 확인한 뒤에만 알림 (004 research R4)
        purges.purgeDue(email);
        members.findByEmail(email).ifPresent(member -> {
            throw new BusinessException(
                    member.isActive() ? ErrorCode.SIGNUP_EMAIL_TAKEN : ErrorCode.SIGNUP_WITHDRAWAL_PENDING);
        });
        String token = SecretTokens.generate();
        verification.verify(token, now);
        return token;
    }
}
