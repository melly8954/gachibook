package com.gachibook.audit;

import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** 기록에 남길 접속 위치 (012 research R7) */
public final class ClientAddress {

    private ClientAddress() {
    }

    /**
     * 지금 요청을 보낸 주소. 믿는 전달 서버를 거쳤으면 원래 주소다 (001 research R2)
     *
     * @throws IllegalStateException 요청을 처리하는 중이 아닐 때. 접속 위치가 없는 기록이 남지 않게 한다
     */
    public static String current() {
        return ((ServletRequestAttributes) RequestContextHolder.currentRequestAttributes()).getRequest()
                .getRemoteAddr();
    }
}
