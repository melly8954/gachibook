package com.gachibook.support;

import com.gachibook.common.address.AddressResult;
import com.gachibook.common.address.AddressSearch;
import com.gachibook.common.address.AddressSearchException;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;

/** 부른 횟수를 세고 실패를 흉내 내는 주소 검색. 결과는 sample 구현과 같다 */
@Primary
public class FakeAddressSearch implements AddressSearch {

    private final AddressSearch sample;
    private final AtomicInteger calls = new AtomicInteger();
    // 서버의 요청 스레드가 읽는 값
    private volatile boolean failing;

    public FakeAddressSearch(@Qualifier("sampleAddressSearch") AddressSearch sample) {
        this.sample = sample;
    }

    @Override
    public Found search(String query, int page) {
        call();
        return sample.search(query, page);
    }

    @Override
    public Optional<AddressResult> find(String roadAddress) {
        call();
        return sample.find(roadAddress);
    }

    private void call() {
        calls.incrementAndGet();
        if (failing) {
            throw new AddressSearchException("시험용 실패");
        }
    }

    public int calls() {
        return calls.get();
    }

    public void setFailing(boolean failing) {
        this.failing = failing;
    }

    public void reset() {
        calls.set(0);
        failing = false;
    }
}
