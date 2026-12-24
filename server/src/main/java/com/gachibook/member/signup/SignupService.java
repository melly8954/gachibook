package com.gachibook.member.signup;

import com.gachibook.common.login.LoginEmail;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.member.account.Member;
import com.gachibook.member.account.MemberRepository;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.member.auth.MemberSessionService.Login;
import com.gachibook.member.auth.SessionKind;
import com.gachibook.member.withdrawal.MemberPurgeService;
import com.gachibook.terms.TermsConsentService;
import java.time.Clock;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원가입 (004 FR-001) */
@Service
public class SignupService {

    private final EmailVerificationRepository verifications;
    private final MemberRepository members;
    private final MemberPurgeService purges;
    private final TermsConsentService consents;
    private final MemberSessionService sessions;
    private final PasswordEncoder encoder;
    private final Clock clock;

    public SignupService(EmailVerificationRepository verifications, MemberRepository members,
            MemberPurgeService purges, TermsConsentService consents, MemberSessionService sessions,
            PasswordEncoder encoder, Clock clock) {
        this.verifications = verifications;
        this.members = members;
        this.purges = purges;
        this.consents = consents;
        this.sessions = sessions;
        this.encoder = encoder;
        this.clock = clock;
    }

    /**
     * 가입하고 바로 로그인
     *
     * <p>하나라도 거절되면 모두 되돌린다. 그래서 약관이 바뀌어 거절되어도 같은 확인 토큰으로 다시 가입할 수 있다(004 research R4).
     *
     * @param previousToken 같은 브라우저에 남아 있던 갱신 토큰. 없으면 null
     */
    @Transactional
    public Login signUp(SignupForm form, SessionKind kind, String previousToken) {
        EmailVerification verification = verifications.findForUpdate(LoginEmail.normalize(form.email()))
                .filter(found -> form.verificationToken() != null
                        && found.isVerifiedBy(form.verificationToken(), clock.instant()))
                .orElseThrow(() -> new BusinessException(ErrorCode.SIGNUP_VERIFICATION_EXPIRED));
        // 삭제 예정 시각이 지난 회원이 이 이메일을 아직 가지고 있을 수 있음 (004 research R8)
        purges.purgeDue(LoginEmail.normalize(form.email()));
        Member member = save(new Member(form.email(), encoder.encode(form.password()), form.name(), form.phone()));
        consents.agree(member.getId(), form.termsOfServiceId(), form.privacyConsentId());
        verifications.delete(verification);
        return sessions.start(member, kind, previousToken);
    }

    // 이메일을 확인한 뒤 가입하기 전에 같은 이메일로 먼저 가입한 회원은 유일 제약이 찾음
    private Member save(Member member) {
        try {
            return members.saveAndFlush(member);
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, Member.EMAIL_UNIQUE)) {
                throw new BusinessException(ErrorCode.SIGNUP_EMAIL_TAKEN);
            }
            throw e;
        }
    }
}
