package com.gachibook.terms;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 약관 동의 처리. 회원가입과 탈퇴한 회원의 삭제(004)가 부른다 */
@Service
public class TermsConsentService {

    private final TermsVersionRepository versions;
    private final TermsConsentRepository consents;
    private final Clock clock;

    public TermsConsentService(TermsVersionRepository versions, TermsConsentRepository consents, Clock clock) {
        this.versions = versions;
        this.consents = consents;
        this.clock = clock;
    }

    /**
     * 필수 동의 두 건의 기록
     *
     * <p>하나라도 지금 시행 중인 버전이 아니면 TERMS_OUTDATED 예외를 던지고 아무것도 남기지 않는다(003 FR-002, SC-002).
     * 동의가 거절되면 회원도 만들어지지 않아야 하므로, 가입과 같은 트랜잭션에서 불러야 한다.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void agree(long memberId, long termsOfServiceId, long privacyConsentId) {
        List<TermsVersion> agreed = versions.findForShare(List.of(termsOfServiceId, privacyConsentId));
        // 자정에 걸친 약관 수정이 끝난 뒤의 내용으로 판단하게, 잠근 뒤에 오늘을 구함 (003 research R4)
        LocalDate today = LocalDate.now(clock);
        requireCurrent(agreed, termsOfServiceId, TermsType.TERMS_OF_SERVICE, today);
        requireCurrent(agreed, privacyConsentId, TermsType.PRIVACY_CONSENT, today);
        consents.saveAll(List.of(new TermsConsent(memberId, termsOfServiceId),
                new TermsConsent(memberId, privacyConsentId)));
    }

    /**
     * 회원의 동의 기록 삭제. 개인정보를 지우면 누구의 동의인지 알 수 없어 남기지 않는다 (004 research R9)
     *
     * @return 지운 기록이 있는지 여부
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean deleteAll(long memberId) {
        return consents.deleteByMemberId(memberId) > 0;
    }

    private void requireCurrent(List<TermsVersion> agreed, long id, TermsType type, LocalDate today) {
        int currentNo = versions.findCurrentNo(type, today);
        boolean current = agreed.stream().anyMatch(terms -> terms.getId() == id && terms.getType() == type
                && TermsStatus.of(terms.getVersionNo(), terms.getEffectiveDate(), today, currentNo) == TermsStatus.CURRENT);
        if (!current) {
            throw new BusinessException(ErrorCode.TERMS_OUTDATED);
        }
    }
}
