package com.gachibook.home.recommend;

import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.home.ExposurePeriod;
import com.gachibook.home.recommend.RecommendationList.Recommendation;
import com.gachibook.program.ProgramRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 추천 프로그램의 변경 (010 FR-002, A-17)
 *
 * <p>012가 같은 트랜잭션에 작업 기록을 더할 수 있게 변경은 공개 메서드에서만 하고, 메서드 하나가 트랜잭션 하나다.
 */
@Service
@Transactional
public class RecommendationService {

    private static final String PROGRAM_UNIQUE = "recommended_program_program_unique";

    private final RecommendedProgramRepository recommendations;
    private final RecommendationQuery query;
    private final ProgramRepository programs;

    public RecommendationService(RecommendedProgramRepository recommendations, RecommendationQuery query,
            ProgramRepository programs) {
        this.recommendations = recommendations;
        this.query = query;
        this.programs = programs;
    }

    /** 맨 뒤에 추가 */
    public Recommendation create(RecommendationCreateForm form) {
        List<FieldError> errors = new ArrayList<>();
        // 저장하는 사이에 지워지지 않게 잠금
        if (programs.findFeaturableForShare(form.programId()).isEmpty()) {
            errors.add(new FieldError("programId", "추천할 수 없는 프로그램입니다. 다시 골라 주십시오."));
        }
        ExposurePeriod period = check(form.startsAt(), form.endsAt(), errors);
        if (recommendations.existsByProgramId(form.programId())) {
            throw duplicated();
        }
        long id = insert(new RecommendedProgram(form.programId(), period,
                recommendations.findLastDisplayOrder() + 1));
        return query.findAll().items().stream().filter(item -> item.id() == id).findFirst().orElseThrow();
    }

    /** 노출 기간 수정 */
    public RecommendationList updatePeriod(long id, RecommendationUpdateForm form) {
        RecommendedProgram found = find(id, form.version());
        found.changePeriod(check(form.startsAt(), form.endsAt(), new ArrayList<>()));
        return saved();
    }

    /** 전체 순서 바꾸기 */
    public RecommendationList reorder(OrderChange change) {
        List<RecommendedProgram> arranged =
                change.arrange(recommendations.findAllByOrderByDisplayOrderAscIdAsc());
        for (int i = 0; i < arranged.size(); i++) {
            arranged.get(i).moveTo(i + 1);
        }
        return saved();
    }

    /** 추천에서 빼기 */
    public void delete(long id, long version) {
        recommendations.delete(find(id, version));
    }

    private RecommendedProgram find(long id, long version) {
        RecommendedProgram found = recommendations.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        VersionCheck.requireSame(found, version);
        return found;
    }

    // 응답에 올라간 버전을 담기 위해 먼저 저장
    private RecommendationList saved() {
        recommendations.flush();
        return query.findAll();
    }

    // 앞의 확인과 저장 사이에 같은 프로그램이 먼저 저장된 경우도 같은 오류로 응답 (010 research R7)
    private long insert(RecommendedProgram added) {
        try {
            return recommendations.saveAndFlush(added).getId();
        } catch (DataIntegrityViolationException e) {
            throw ConstraintViolations.isViolationOf(e, PROGRAM_UNIQUE) ? duplicated() : e;
        }
    }

    private static ExposurePeriod check(Instant startsAt, Instant endsAt, List<FieldError> errors) {
        ExposurePeriod period = new ExposurePeriod(startsAt, endsAt);
        period.check(errors);
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
        return period;
    }

    private static BusinessException duplicated() {
        return new BusinessException(ErrorCode.RECOMMENDATION_DUPLICATED);
    }
}
