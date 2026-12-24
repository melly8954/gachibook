package com.gachibook.terms;

import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.terms.PublicTerms.PublicTermsVersion;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

// 012가 같은 트랜잭션에 운영 기록을 더할 수 있게 변경은 공개 메서드에서만 함 (003 research R7)
@Service
public class TermsService {

    // 003 FR-002: 시행일은 게시하거나 고친 날로부터 7일 뒤 이후
    private static final int NOTICE_DAYS = 7;
    private static final String TYPE_NO_UNIQUE = "terms_version_type_no_unique";
    private static final String NOTICE_PERIOD = "terms_version_notice_period";

    private final TermsVersionRepository versions;
    private final TransactionTemplate transaction;
    private final Clock clock;

    public TermsService(TermsVersionRepository versions, TransactionTemplate transaction, Clock clock) {
        this.versions = versions;
        this.transaction = transaction;
        this.clock = clock;
    }

    /** 손님이 보는 현재 버전과 시행 예정 버전 조회 */
    @Transactional(readOnly = true)
    public PublicTerms getPublic(TermsType type) {
        LocalDate today = today();
        TermsVersion current = versions.findFirstByTypeAndEffectiveDateLessThanEqualOrderByVersionNoDesc(type, today)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        TermsVersion upcoming = findUpcoming(type, today).orElse(null);
        return new PublicTerms(type, PublicTermsVersion.from(current),
                upcoming == null ? null : PublicTermsVersion.from(upcoming));
    }

    /** 한 종류의 버전 목록 조회 */
    @Transactional(readOnly = true)
    public PageResponse<AdminTermsSummary> getPage(TermsType type, PageQuery query) {
        var pageable = query.toPageable(Set.of("versionNo"), Sort.by("versionNo").descending());
        LocalDate today = today();
        int currentNo = versions.findCurrentNo(type, today);
        return PageResponse.from(versions.findByType(type, pageable).map(terms -> AdminTermsSummary.of(terms,
                TermsStatus.of(terms.getVersionNo(), terms.getEffectiveDate(), today, currentNo))));
    }

    /** 버전 하나 조회 */
    @Transactional(readOnly = true)
    public AdminTermsVersion get(long id) {
        TermsVersion terms = versions.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        LocalDate today = today();
        int currentNo = versions.findCurrentNo(terms.getType(), today);
        return AdminTermsVersion.of(terms,
                TermsStatus.of(terms.getVersionNo(), terms.getEffectiveDate(), today, currentNo));
    }

    /** 새 버전 등록. 시행 예정 버전은 종류마다 하나만 둔다 (003 FR-002) */
    // 저장이 겹쳐 실패한 트랜잭션에서는 먼저 저장된 버전을 조회할 수 없어 트랜잭션을 메서드 안에서 연다
    public AdminTermsVersion create(TermsCreateForm form) {
        try {
            return transaction.execute(status -> insert(form));
        } catch (DataIntegrityViolationException e) {
            if (ConstraintViolations.isViolationOf(e, TYPE_NO_UNIQUE)) {
                throw upcomingExists(findUpcoming(form.type(), today()).map(TermsVersion::getId).orElse(null));
            }
            // 확인한 뒤 저장하기 전에 자정을 넘긴 경우
            throw ConstraintViolations.isViolationOf(e, NOTICE_PERIOD) ? tooEarly() : e;
        }
    }

    /** 시행 예정 버전 수정 */
    @Transactional
    public AdminTermsVersion update(long id, TermsUpdateForm form) {
        TermsVersion terms = findUpcomingForUpdate(id, form.version());
        requireNotice(form.effectiveDate(), today());
        terms.change(form.body(), form.effectiveDate());
        // 응답에 올라간 버전을 담기 위해 먼저 저장
        versions.flush();
        return AdminTermsVersion.of(terms, TermsStatus.UPCOMING);
    }

    /** 시행 예정 버전 삭제 */
    @Transactional
    public void delete(long id, long version) {
        versions.delete(findUpcomingForUpdate(id, version));
    }

    // 003 research R2: 시행 예정 여부와 다음 번호를 한 번 읽은 행으로 정해야, 동시에 등록할 때 반드시 같은 번호가 되어 하나만 저장된다
    private AdminTermsVersion insert(TermsCreateForm form) {
        Optional<TermsVersion> latest = versions.findFirstByTypeOrderByVersionNoDesc(form.type());
        LocalDate today = today();
        latest.filter(terms -> terms.isUpcoming(today)).ifPresent(terms -> {
            throw upcomingExists(terms.getId());
        });
        requireNotice(form.effectiveDate(), today);
        int nextNo = latest.map(TermsVersion::getVersionNo).orElse(0) + 1;
        TermsVersion created = versions.saveAndFlush(
                new TermsVersion(form.type(), nextNo, form.body(), form.effectiveDate()));
        return AdminTermsVersion.of(created, TermsStatus.UPCOMING);
    }

    // 자정에 걸친 처리가 시행된 버전을 바꾸지 않게, 잠근 뒤에 오늘을 구함 (003 research R2)
    private TermsVersion findUpcomingForUpdate(long id, long version) {
        TermsVersion terms = versions.findForUpdate(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (!terms.isUpcoming(today())) {
            throw new BusinessException(ErrorCode.TERMS_ALREADY_EFFECTIVE);
        }
        VersionCheck.requireSame(terms, version);
        return terms;
    }

    private Optional<TermsVersion> findUpcoming(TermsType type, LocalDate today) {
        return versions.findFirstByTypeAndEffectiveDateGreaterThanOrderByVersionNoDesc(type, today);
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private static void requireNotice(LocalDate effectiveDate, LocalDate today) {
        if (effectiveDate.isBefore(today.plusDays(NOTICE_DAYS))) {
            throw tooEarly();
        }
    }

    private static BusinessException tooEarly() {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError("effectiveDate",
                "시행일은 오늘부터 " + NOTICE_DAYS + "일 뒤 이후로 골라 주세요.")));
    }

    private static BusinessException upcomingExists(Long upcomingId) {
        ErrorCode code = ErrorCode.TERMS_UPCOMING_EXISTS;
        return new BusinessException(code, code.defaultMessage(),
                upcomingId == null ? null : Map.of("upcomingId", upcomingId));
    }
}
