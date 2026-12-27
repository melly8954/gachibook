package com.gachibook.booking.host;

import com.gachibook.audit.access.AccessConditions;
import com.gachibook.audit.access.AccessRecorder;
import com.gachibook.booking.core.Booking;
import com.gachibook.booking.core.BookingRepository;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 호스트가 예약자의 이름과 연락처를 보는 곳. 기록하지 못하면 보이지 않는다 (012 FR-012, FR-006)
 *
 * <p>응답에 보인 예약자를 적는다. 탈퇴 유예 중인 손님도 호스트에게 보이므로 회원의 상태로 거르지 않는다(012 research R9).
 */
@Service
@Transactional
public class HostBookingViewService {

    private static final String SEARCH_LABEL = "예약 번호·이름·연락처";
    private static final Pattern PHONE_LIKE = Pattern.compile("[-0-9\\s]+");

    private final HostBookingQuery query;
    private final BookingRepository bookings;
    private final AccessRecorder access;

    public HostBookingViewService(HostBookingQuery query, BookingRepository bookings, AccessRecorder access) {
        this.query = query;
        this.bookings = bookings;
        this.access = access;
    }

    /** 자기 프로그램에 들어온 예약의 한 쪽 */
    public PageResponse<HostBookingItem> find(long hostMemberId, HostBookingQuery.Condition condition,
            PageQuery page) {
        PageResponse<HostBookingItem> found = query.find(hostMemberId, condition, page);
        List<Long> shown = found.items().stream()
                .filter(item -> item.guestName() != null || item.guestPhone() != null).map(HostBookingItem::id)
                .toList();
        List<Long> guests = bookings.findAllById(shown).stream().map(Booking::getMemberId).distinct().toList();
        access.recordHostList(hostMemberId, guests, searched(condition.q()));
        return found;
    }

    /** 자기 프로그램에 들어온 예약의 상세 */
    public HostBookingDetail get(long hostMemberId, long id) {
        HostBookingDetail detail = query.get(hostMemberId, id);
        if (detail.guestName() != null || detail.guestPhone() != null) {
            access.recordHostDetail(hostMemberId, bookings.findById(id).orElseThrow().getMemberId());
        }
        return detail;
    }

    // 검색 칸이 하나라 무엇을 찾았는지는 글의 모양으로 가름
    private static AccessConditions searched(String q) {
        return q != null && PHONE_LIKE.matcher(q).matches() ? new AccessConditions().phone(SEARCH_LABEL, q)
                : new AccessConditions().name(SEARCH_LABEL, q);
    }
}
