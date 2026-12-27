package com.gachibook.member.admin;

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
 * <p>012의 접근 기록은 {@link #create}에 붙는다. 기록하지 못하면 파일도 나가지 않게 조회, 파일 만들기, 기록을
 * 트랜잭션 하나에서 끝낸다.
 */
@Service
@Transactional
public class MemberExportService {

    private static final List<String> HEADERS = List.of("이름", "이메일", "연락처", "가입일", "호스트 여부", "상태",
            "삭제 예정일");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ClockConfig.KST);

    private final AdminMemberQuery members;
    private final ExportLimit limit;
    private final Clock clock;

    public MemberExportService(AdminMemberQuery members, ExportLimit limit, Clock clock) {
        this.members = members;
        this.limit = limit;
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

    // 012가 기록할 운영자, 조건, 건수, 원본 여부, 사유가 모두 있는 곳 (011 integration 3장)
    private ExportedFile create(AdminMemberQuery.Condition condition, boolean original, String reason,
            long operatorId) {
        List<AdminMemberQuery.ExportRow> rows = members.findForExport(condition, limit.rowsToRead());
        limit.check(rows);
        ExcelFile file = new ExcelFile("회원", HEADERS, rows.stream().map(row -> cells(row, original)).toList());
        Instant now = clock.instant();
        return original ? ExportedFile.original("회원목록", file, now) : ExportedFile.masked("회원목록", file, now);
    }

    private static List<Object> cells(AdminMemberQuery.ExportRow row, boolean original) {
        return Arrays.asList(row.name(), original ? row.email() : EmailMask.mask(row.email()),
                original ? PhoneFormat.format(row.phone()) : PhoneMask.mask(row.phone()), DATE.format(row.joinedAt()),
                row.host() ? "예" : "아니요", StatusName.ofMember(row.status()),
                row.deletionScheduledAt() == null ? null : DATE.format(row.deletionScheduledAt()));
    }
}
