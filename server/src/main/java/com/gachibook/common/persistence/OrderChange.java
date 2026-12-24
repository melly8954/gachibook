package com.gachibook.common.persistence;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 목록 전체의 순서 바꾸기 요청 (003 research R8) */
public record OrderChange(
        @Schema(description = "새 순서대로 적은 전체 항목")
        @NotNull(message = "순서를 바꿀 항목이 필요합니다.")
        List<@NotNull(message = "순서를 바꿀 항목이 필요합니다.") @Valid Item> items) {

    @Schema(name = "OrderChangeItem")
    public record Item(
            @NotNull(message = "항목의 ID가 필요합니다.") Long id,
            @NotNull(message = "항목의 버전이 필요합니다.") Long version) {
    }

    /**
     * 지금 목록을 요청한 순서로 늘어놓기
     *
     * <p>화면을 연 뒤에 항목이 추가·삭제·수정됐으면 001 FR-022에 따라 409 예외를 던진다.
     */
    public <T extends MutableEntity> List<T> arrange(List<T> current) {
        Map<Long, T> left = new HashMap<>();
        current.forEach(entity -> left.put(entity.getId(), entity));
        List<T> arranged = new ArrayList<>();
        for (Item item : items) {
            // 꺼내면서 지우므로 같은 항목을 두 번 보낸 것도 걸림
            T entity = left.remove(item.id());
            if (entity == null) {
                throw new BusinessException(ErrorCode.CONFLICT_MODIFIED);
            }
            VersionCheck.requireSame(entity, item.version());
            arranged.add(entity);
        }
        if (!left.isEmpty()) {
            throw new BusinessException(ErrorCode.CONFLICT_MODIFIED);
        }
        return arranged;
    }
}
