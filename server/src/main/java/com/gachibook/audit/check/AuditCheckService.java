package com.gachibook.audit.check;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChange;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.check.AuditCheckMonths.AuditCheckMonth;
import com.gachibook.common.persistence.AlreadyProcessedException;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.time.ClockConfig;
import com.gachibook.operator.account.OperatorAccount;
import com.gachibook.operator.account.OperatorAccountRepository;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 달마다 하는 운영 기록의 점검 표시 (012 FR-011, research R12) */
@Service
@Transactional
public class AuditCheckService {

    private static final int VISIBLE_MONTHS = 12;
    private static final String MONTH_UNIQUE = "audit_check_month_unique";
    private static final DateTimeFormatter MONTH_NAME = DateTimeFormatter.ofPattern("uuuu년 M월");

    /** 이미 처리된 요청에 알려 주는 지금 상태 (audit-api 7장) */
    private enum Status {
        CHECKED
    }

    private final AuditCheckRepository checks;
    private final OperatorAccountRepository operators;
    private final ActionRecorder audit;
    private final JdbcClient jdbc;
    private final Clock clock;

    public AuditCheckService(AuditCheckRepository checks, OperatorAccountRepository operators, ActionRecorder audit,
            JdbcClient jdbc, Clock clock) {
        this.checks = checks;
        this.operators = operators;
        this.audit = audit;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** 달마다의 점검 상태. 지난달부터 거꾸로 보인다 */
    @Transactional(readOnly = true)
    public AuditCheckMonths getMonths() {
        List<YearMonth> visible = visibleMonths();
        Map<YearMonth, AuditCheck> checked = checks
                .findByMonthIn(visible.stream().map(month -> month.atDay(1)).toList()).stream()
                .collect(Collectors.toMap(AuditCheck::getMonth, Function.identity()));
        return new AuditCheckMonths(visible.stream().map(month -> AuditCheckMonth.of(month, checked.get(month)))
                .toList());
    }

    /** 점검 완료 표시. 한 번 표시하면 고칠 수 없다 */
    public void check(AuditCheckForm form, long operatorId) {
        if (!visibleMonths().contains(form.month())) {
            throw BusinessException.invalidFields(List.of(new FieldError("month", "점검할 수 있는 달이 아닙니다.")));
        }
        OperatorAccount operator = operators.findById(operatorId)
                .orElseThrow(() -> new BusinessException(ErrorCode.UNAUTHENTICATED));
        try {
            checks.saveAndFlush(new AuditCheck(form.month(), operator, form.memo()));
        } catch (DataIntegrityViolationException e) {
            throw ConstraintViolations.isViolationOf(e, MONTH_UNIQUE) ? new AlreadyProcessedException(Status.CHECKED)
                    : e;
        }
        audit.record(operatorId, AuditAction.AUDIT_CHECKED, AuditTarget.month(MONTH_NAME.format(form.month())),
                form.memo(), List.of(new AuditChange("점검", null, "완료")));
    }

    // 012 research R12: 이번 달은 끝나지 않아 뺌. 서비스를 열기 전의 달이 점검하지 않은 것으로 보이지 않게 첫 기록보다 앞선 달도 뺌
    private List<YearMonth> visibleMonths() {
        // 비어 있는 테이블의 null은 least가 건너뜀
        OffsetDateTime oldest = jdbc.sql("""
                select least((select min(created_at) from audit_log), (select min(created_at) from access_log),
                             (select min(created_at) from purge_log)) as oldest""")
                .query((row, number) -> row.getObject("oldest", OffsetDateTime.class)).list().getFirst();
        if (oldest == null) {
            return List.of();
        }
        YearMonth first = YearMonth.from(oldest.atZoneSameInstant(ClockConfig.KST));
        return Stream.iterate(YearMonth.now(clock).minusMonths(1), month -> month.minusMonths(1)).limit(VISIBLE_MONTHS)
                .takeWhile(month -> !month.isBefore(first)).toList();
    }
}
