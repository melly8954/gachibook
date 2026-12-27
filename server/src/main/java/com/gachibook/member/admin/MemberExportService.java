package com.gachibook.member.admin;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.common.export.ExcelFile;
import com.gachibook.common.export.ExportLimit;
import com.gachibook.common.export.ExportedFile;
import com.gachibook.common.export.PhoneFormat;
import com.gachibook.common.export.StatusName;
import com.gachibook.common.privacy.EmailMask;
import com.gachibook.common.privacy.PhoneMask;
import com.gachibook.common.time.ClockConfig;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 회원 목록 내려받기 (011 FR-005, research R7, R9)
 *
 * <p>기록하지 못하면 파일도 나가지 않게 조회, 파일 만들기, 접근 기록을 트랜잭션 하나에서 끝낸다(012 FR-006).
 */
@Service
@Transactional
public class MemberExportService {

    private static final List<String> HEADERS = List.of("이름", "이메일", "연락처", "가입일", "호스트 여부", "상태",
            "삭제 예정일");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ClockConfig.KST);

    private final AdminMemberQuery members;
    private final ExportLimit limit;
    private final AccessRecorder access;
    private final Clock clock;

    public MemberExportService(AdminMemberQuery members, ExportLimit limit, AccessRecorder access,
            Clock clock) {
        this.members = members;
        this.limit = limit;
        this.access = access;
        this.clock = clock;
    }

    /** 이메일과 연락처를 가린 파일 */
    public ExportedFile export(AdminMemberQuery.Condition condition, long operatorId) {
        return create(condition, false, null, operatorId);
    }

    /** 가리지 않고 열기 비밀번호를 건 파일 */
    public ExportedFile exportOriginal(AdminMemberQuery.Condition condition, String reason, long operatorId) {
        return create(condition, true, reason, operatorId);
    }

    private ExportedFile create(AdminMemberQuery.Condition condition, boolean original, String reason,
            long operatorId) {
        List<AdminMemberQuery.ExportRow> rows = members.findForExport(condition, limit.rowsToRead());
        limit.check(rows);
        ExcelFile file = new ExcelFile("회원", HEADERS, rows.stream().map(row -> cells(row, original)).toList());
        access.recordExport(operatorId, AuditScreen.A_08, conditionsOf(condition), rows.size(), original, reason);
        Instant now = clock.instant();
        return original ? ExportedFile.original("회원목록", file, now) : ExportedFile.masked("회원목록", file, now);
    }

    // 이름은 A-08의 조건 이름과 같음
    private static AccessConditions conditionsOf(AdminMemberQuery.Condition condition) {
        return new AccessConditions().name("이름", condition.name()).email("이메일", condition.email())
                .plain("가입일 시작", condition.joinedFrom()).plain("가입일 끝", condition.joinedTo())
                .plain("호스트 여부", condition.host() == null ? null : condition.host() ? "예" : "아니요")
                .plain("상태", condition.status() == null ? null : StatusName.ofMember(condition.status()));
    }

    private static List<Object> cells(AdminMemberQuery.ExportRow row, boolean original) {
        return Arrays.asList(row.name(), original ? row.email() : EmailMask.mask(row.email()),
                original ? PhoneFormat.format(row.phone()) : PhoneMask.mask(row.phone()), DATE.format(row.joinedAt()),
                row.host() ? "예" : "아니요", StatusName.ofMember(row.status()),
                row.deletionScheduledAt() == null ? null : DATE.format(row.deletionScheduledAt()));
    }
}
