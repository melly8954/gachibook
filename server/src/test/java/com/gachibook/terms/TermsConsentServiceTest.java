package com.gachibook.terms;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.ConcurrentRequests.Sql;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.support.TransactionTemplate;

class TermsConsentServiceTest extends TermsTestBase {

    private static final long MEMBER = 7;

    @Autowired
    TermsConsentService consents;

    @Autowired
    TransactionTemplate signUp;

    // 동의 기록은 있는 회원만 가리킬 수 있음
    @BeforeEach
    void member() {
        jdbc.execute("""
                truncate program, program_image, program_schedule, schedule_session, booking, booking_history,
                         banner, recommended_program, schedule_announcement""");
        jdbc.execute("delete from notification_setting");
        jdbc.execute("delete from member");
        jdbc.update("""
                insert into member (id, email, password_hash, name, phone, status, session_epoch, version, created_at,
                                    updated_at)
                overriding system value
                values (?, 'gachi@example.com', 'hash', '김가치', '01012345678', 'ACTIVE', 0, 0, now(), now())""", MEMBER);
    }

    @Test
    void 두_문서의_현재_버전이면_두_건을_기록한다() {
        agree(serviceV1, consentV1);

        assertThat(jdbc.queryForList("select terms_version_id from terms_consent where member_id = ? order by id",
                Long.class, MEMBER)).containsExactly(serviceV1, consentV1);
        assertThat(jdbc.queryForList("select created_at from terms_consent", java.sql.Timestamp.class))
                .allSatisfy(at -> assertThat(at.toInstant()).isEqualTo(Instant.parse("2027-03-10T03:00:00Z")));
    }

    // 003 SC-002, 수용 시나리오 4
    @Test
    void 가입_화면을_보는_사이_시행된_버전이_있으면_거절한다() {
        long v2 = insert(SERVICE, 2, TODAY.plusDays(1));
        clock.setTo(TODAY.plusDays(1).atStartOfDay());

        expectOutdated(serviceV1, consentV1);
        agree(v2, consentV1);
        assertThat(consentCount()).isEqualTo(2);
    }

    @Test
    void 현재_버전이_아닌_것이_하나라도_있으면_아무것도_남지_않는다() {
        long upcoming = insert(CONSENT, 2, TODAY.plusDays(1));

        expectOutdated(serviceV1, upcoming);
        expectOutdated(serviceV1, policyV1);
        expectOutdated(consentV1, serviceV1);
        expectOutdated(serviceV1, serviceV1);
        expectOutdated(serviceV1, 999);
        expectOutdated(999, consentV1);
    }

    @Test
    void 약관을_고치는_중이면_끝난_뒤의_내용으로_판단한다() throws Exception {
        long v2 = insert(SERVICE, 2, TODAY.plusDays(1));
        clock.setTo(TODAY.plusDays(1).atStartOfDay());
        Sql postpone = Sql.of("update terms_version set effective_date = '2027-04-01', version = 1 where id = " + v2);

        ConcurrentRequests.duringUncommitted(dataSource, postpone, () -> {
            expectOutdated(v2, consentV1);
            return null;
        });
    }

    @Test
    void 트랜잭션_없이_부르면_실패한다() {
        assertThatExceptionOfType(IllegalTransactionStateException.class)
                .isThrownBy(() -> consents.agree(MEMBER, serviceV1, consentV1));
        assertThat(consentCount()).isZero();
    }

    @Test
    void 가입이_취소되면_동의_기록도_남지_않는다() {
        signUp.executeWithoutResult(status -> {
            consents.agree(MEMBER, serviceV1, consentV1);
            status.setRollbackOnly();
        });

        assertThat(consentCount()).isZero();
    }

    private void agree(long serviceId, long privacyId) {
        signUp.executeWithoutResult(status -> consents.agree(MEMBER, serviceId, privacyId));
    }

    private void expectOutdated(long serviceId, long privacyId) {
        assertThatExceptionOfType(BusinessException.class).isThrownBy(() -> agree(serviceId, privacyId))
                .satisfies(e -> assertThat(e.code()).isEqualTo(ErrorCode.TERMS_OUTDATED));
        assertThat(consentCount()).isZero();
    }

    private int consentCount() {
        return jdbc.queryForObject("select count(*) from terms_consent", Integer.class);
    }
}
