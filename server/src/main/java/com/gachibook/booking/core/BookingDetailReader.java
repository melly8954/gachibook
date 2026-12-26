package com.gachibook.booking.core;

import com.gachibook.image.ImageFiles;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.program.Program;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 손님과 호스트의 예약 화면이 함께 쓰는 내용의 조회 */
@Component
@Transactional(readOnly = true)
public class BookingDetailReader {

    private final BookingHistoryRepository histories;
    private final StoredImageRepository images;
    private final ImageFiles files;

    public BookingDetailReader(BookingHistoryRepository histories, StoredImageRepository images, ImageFiles files) {
        this.histories = histories;
        this.images = images;
        this.files = files;
    }

    /** 거절됨과 취소의 사유. 없거나 개인정보를 지우며 비웠으면 null (008 research R9) */
    public BookingReasonView findReason(Booking booking) {
        return switch (booking.getStatus()) {
            case REJECTED, CANCELLED_BY_GUEST, CANCELLED_BY_HOST -> histories
                    .findFirstByBookingIdAndKindOrderByIdDesc(booking.getId(), BookingHistory.Kind.STATUS)
                    .filter(last -> last.getReasonCode() != null || last.getReasonText() != null)
                    .map(last -> new BookingReasonView(last.getReasonCode(), last.getReasonText())).orElse(null);
            default -> null;
        };
    }

    /** 작은 대표 사진의 주소. 사진이 지워졌으면 null */
    public String findCoverUrl(Program program) {
        List<Long> ids = program.getImageIds();
        return ids.isEmpty() ? null : images.findById(ids.getFirst()).map(this::coverUrlOf).orElse(null);
    }

    /** @param cover 사진이 지워졌으면 null이고, 그때는 null을 돌려준다 */
    public String coverUrlOf(StoredImage cover) {
        return cover == null ? null : files.find(cover, ImageSize.SMALL).url();
    }
}
