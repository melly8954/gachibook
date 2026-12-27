package com.gachibook.common.export;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** 한 번에 내려받을 수 있는 건수 (011 FR-005, research R7) */
@Component
public class ExportLimit {

    private final int maxRows;

    public ExportLimit(@Value("${gachibook.export.max-rows}") int maxRows) {
        this.maxRows = maxRows;
    }

    /** 읽을 건수. 넘었는지 알 수 있게 상한보다 하나 많다 */
    public int rowsToRead() {
        return maxRows + 1;
    }

    /** {@link #rowsToRead()}만큼 읽은 결과가 상한을 넘으면 거절한다 */
    public void check(List<?> rows) {
        if (rows.size() > maxRows) {
            throw new BusinessException(ErrorCode.EXPORT_LIMIT_EXCEEDED, null, Map.of("limit", maxRows));
        }
    }
}
