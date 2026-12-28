package com.gachibook.audit.purge;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 개인정보를 지운 기록을 남기는 곳. 지우는 트랜잭션에서 부르며, 남기지 못하면 삭제도 되돌아간다 (012 FR-004, FR-006) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
public class PurgeRecorder {

    private static final String REASON = "회원 탈퇴";
    private static final String PROCESSED_BY = "시스템";
    // 회원 행에 있어 늘 지워지는 것
    private static final Set<PurgedItem> ALWAYS =
            EnumSet.of(PurgedItem.NAME, PurgedItem.EMAIL, PurgedItem.PHONE, PurgedItem.PASSWORD);

    private final PurgeLogRepository logs;

    public PurgeRecorder(PurgeLogRepository logs) {
        this.logs = logs;
    }

    /** @param purged 회원 행 말고 실제로 지운 항목 */
    public void record(long memberId, Collection<PurgedItem> purged) {
        Set<PurgedItem> items = EnumSet.copyOf(ALWAYS);
        items.addAll(purged);
        logs.save(new PurgeLog(memberId, items.stream().map(PurgedItem::label).toList(), REASON, PROCESSED_BY));
    }
}
