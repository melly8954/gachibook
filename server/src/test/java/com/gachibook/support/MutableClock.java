package com.gachibook.support;

import com.gachibook.common.time.ClockConfig;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/** 테스트가 시각을 바꾸는 시계. 공통 시계(ClockConfig)를 대신하며, 정하지 않으면 실제 시각이다 */
public class MutableClock extends Clock {

    private final ZoneId zone;
    // 서버의 요청 스레드가 읽는 값
    private volatile Instant fixed;

    public MutableClock() {
        this(ClockConfig.KST);
    }

    private MutableClock(ZoneId zone) {
        this.zone = zone;
    }

    /** 한국 시각으로 고정 */
    public void setTo(LocalDateTime kst) {
        fixed = kst.atZone(ClockConfig.KST).toInstant();
    }

    public void setTo(Instant instant) {
        fixed = instant;
    }

    /** 지금 시각에서 앞으로 돌려 고정. 기한을 실제로 기다리지 않고 확인한다 */
    public void advance(Duration duration) {
        fixed = instant().plus(duration);
    }

    public void reset() {
        fixed = null;
    }

    @Override
    public Instant instant() {
        Instant now = fixed;
        return now == null ? Instant.now() : now;
    }

    @Override
    public ZoneId getZone() {
        return zone;
    }

    @Override
    public Clock withZone(ZoneId other) {
        return Clock.fixed(instant(), other);
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        @Primary
        MutableClock mutableClock() {
            return new MutableClock();
        }
    }
}
