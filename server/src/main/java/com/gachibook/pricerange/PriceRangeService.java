package com.gachibook.pricerange;

import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 012가 같은 트랜잭션에 운영 기록을 더할 수 있게 변경은 공개 메서드에서만 함 (003 research R7)
@Service
@Transactional
public class PriceRangeService {

    private static final String NO_OVERLAP = "price_range_no_overlap";

    private final PriceRangeRepository ranges;

    public PriceRangeService(PriceRangeRepository ranges) {
        this.ranges = ranges;
    }

    /** 손님 검색에 쓰는 가격 구간 조회 */
    @Transactional(readOnly = true)
    public PublicPriceRangeList getPublic() {
        return PublicPriceRangeList.from(all());
    }

    /** 가격 구간 전체와 빈틈 조회 */
    @Transactional(readOnly = true)
    public AdminPriceRangeList getAll() {
        return AdminPriceRangeList.from(all());
    }

    /** 맨 뒤에 추가 */
    public AdminPriceRangeList create(PriceRangeCreateForm form) {
        requireUpperAboveLower(form.lowerBound(), form.upperBound());
        List<PriceRange> current = all();
        requireNoOverlap(current, form.lowerBound(), form.upperBound());
        int lastOrder = current.isEmpty() ? 0 : current.getLast().getDisplayOrder();
        saveBounds(new PriceRange(form.lowerBound(), form.upperBound(), lastOrder + 1));
        return AdminPriceRangeList.from(all());
    }

    /** 하한과 상한 수정 */
    public AdminPriceRangeList update(long id, PriceRangeUpdateForm form) {
        requireUpperAboveLower(form.lowerBound(), form.upperBound());
        PriceRange range = find(id, form.version());
        List<PriceRange> others = all().stream().filter(other -> other != range).toList();
        requireNoOverlap(others, form.lowerBound(), form.upperBound());
        range.change(form.lowerBound(), form.upperBound());
        saveBounds(range);
        return AdminPriceRangeList.from(all());
    }

    /** 전체 순서 바꾸기 */
    public AdminPriceRangeList reorder(OrderChange change) {
        List<PriceRange> arranged = change.arrange(all());
        for (int i = 0; i < arranged.size(); i++) {
            arranged.get(i).moveTo(i + 1);
        }
        // 응답에 올라간 버전을 담기 위해 먼저 저장
        ranges.flush();
        return AdminPriceRangeList.from(arranged);
    }

    /** 삭제 */
    public AdminPriceRangeList delete(long id, long version) {
        ranges.delete(find(id, version));
        ranges.flush();
        return AdminPriceRangeList.from(all());
    }

    private List<PriceRange> all() {
        return ranges.findAllByOrderByDisplayOrderAscIdAsc();
    }

    private PriceRange find(long id, long version) {
        PriceRange range = ranges.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        VersionCheck.requireSame(range, version);
        return range;
    }

    private static void requireUpperAboveLower(int lower, Integer upper) {
        if (upper != null && upper <= lower) {
            throw BusinessException.invalidFields(
                    List.of(new ApiError.FieldError("upperBound", "상한은 하한보다 커야 합니다.")));
        }
    }

    // 003 FR-003: 구간끼리 겹칠 수 없음
    private static void requireNoOverlap(List<PriceRange> others, int lower, Integer upper) {
        if (others.stream().anyMatch(other -> other.overlaps(lower, upper))) {
            throw overlapped();
        }
    }

    // 앞의 겹침 확인과 저장 사이에 겹치는 구간이 먼저 저장된 경우도 같은 오류로 응답
    private void saveBounds(PriceRange range) {
        try {
            ranges.saveAndFlush(range);
        } catch (DataIntegrityViolationException e) {
            throw ConstraintViolations.isViolationOf(e, NO_OVERLAP) ? overlapped() : e;
        } catch (PessimisticLockingFailureException e) {
            // 배타 제약은 행을 넣은 뒤 확인하므로 겹치는 두 저장이 서로를 기다리면 DB가 한쪽을 취소한다
            throw overlapped();
        }
    }

    private static BusinessException overlapped() {
        return new BusinessException(ErrorCode.PRICE_RANGE_OVERLAPPED);
    }
}
