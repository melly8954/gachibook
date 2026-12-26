package com.gachibook.booking.host;

import com.gachibook.common.response.BusinessException;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** 여러 건 확정 (008 FR-004, research R11) */
@Service
public class BookingBulkConfirmService {

    private static final Logger log = LoggerFactory.getLogger(BookingBulkConfirmService.class);

    /** 확정한 결과 */
    public record BulkConfirmResult(
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED) int confirmedCount,
            @Schema(requiredMode = Schema.RequiredMode.REQUIRED,
                    description = "그사이 처리할 수 없게 되었거나 자기 예약이 아닌 건수") int skippedCount) {
    }

    private final HostBookingService service;

    public BookingBulkConfirmService(HostBookingService service) {
        this.service = service;
    }

    /** 고른 신청의 확정. 한 건씩 다른 트랜잭션으로 처리해 한 건의 실패가 나머지를 되돌리지 않는다 */
    public BulkConfirmResult confirmAll(long hostMemberId, List<Long> bookingIds) {
        List<Long> ids = bookingIds.stream().distinct().sorted().toList();
        int confirmed = 0;
        for (long id : ids) {
            if (confirm(hostMemberId, id)) {
                confirmed++;
            }
        }
        return new BulkConfirmResult(confirmed, ids.size() - confirmed);
    }

    private boolean confirm(long hostMemberId, long id) {
        try {
            service.confirm(hostMemberId, id);
            return true;
        } catch (BusinessException e) {
            return false;
        } catch (RuntimeException e) {
            log.error("예약 {} 확정 실패: {}", id, e.getClass().getName());
            return false;
        }
    }
}
