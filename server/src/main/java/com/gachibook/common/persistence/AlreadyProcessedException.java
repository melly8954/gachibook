package com.gachibook.common.persistence;

import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.util.Map;

/** 승인·거절·취소 같은 처리를 지금 상태에서 할 수 없을 때의 예외 (001 FR-022, api-common 4장) */
public class AlreadyProcessedException extends BusinessException {

    public AlreadyProcessedException(Enum<?> currentStatus) {
        super(ErrorCode.ALREADY_PROCESSED, ErrorCode.ALREADY_PROCESSED.defaultMessage(),
                Map.of("currentStatus", currentStatus.name()));
    }
}
