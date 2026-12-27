package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.push.AppPushSender;
import com.gachibook.common.push.PushContent;
import com.gachibook.common.push.PushResult;
import com.gachibook.common.push.WebPushSender;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/** 보낸 푸시를 모아 두는 가짜. 앱 푸시와 브라우저 알림을 함께 대신한다 */
public class FakePushSender implements AppPushSender, WebPushSender {

    private static final long TIMEOUT_SECONDS = 15;

    /** @param address 푸시 토큰이나 구독 주소 */
    public record Sent(String address, PushContent content) {
    }

    private final BlockingQueue<Sent> sent = new LinkedBlockingQueue<>();
    private final Map<String, PushResult> answers = new ConcurrentHashMap<>();
    private final Map<String, PushResult> receipts = new ConcurrentHashMap<>();
    private final List<String> askedTickets = new ArrayList<>();
    private final AtomicInteger tickets = new AtomicInteger();
    // 서버의 발송 스레드가 읽는 값
    private volatile boolean broken;
    private volatile Runnable onSend = () -> { };

    @Override
    public List<PushResult> send(List<AppPush> pushes) {
        assertThat(pushes).hasSizeLessThanOrEqualTo(MAX_MESSAGES);
        onSend.run();
        return pushes.stream()
                .map(push -> answer(push.token(), push.content(), "ticket-" + tickets.incrementAndGet())).toList();
    }

    @Override
    public PushResult send(Subscription subscription, PushContent content) {
        return answer(subscription.endpoint(), content, null);
    }

    private PushResult answer(String address, PushContent content, String ticketId) {
        // 외부를 기다리는 동안 DB 연결을 붙잡지 않아야 함 (009 research R6)
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        sent.add(new Sent(address, content));
        if (broken) {
            throw new IllegalStateException(address + content.body());
        }
        return answers.getOrDefault(address, PushResult.sent(ticketId));
    }

    @Override
    public Map<String, PushResult> findReceipts(List<String> ticketIds) {
        assertThat(TransactionSynchronizationManager.isActualTransactionActive()).isFalse();
        askedTickets.addAll(ticketIds);
        Map<String, PushResult> found = new ConcurrentHashMap<>(receipts);
        found.keySet().retainAll(ticketIds);
        return found;
    }

    /** 이 주소로 보내면 받을 결과. 정하지 않으면 성공이다 */
    public void answer(String address, PushResult result) {
        answers.put(address, result);
    }

    public void succeed(String address) {
        answers.remove(address);
    }

    public void receipt(String ticketId, PushResult result) {
        receipts.put(ticketId, result);
    }

    /** 도착을 확인한 접수 번호를 꺼냄 */
    public List<String> takeAskedTickets() {
        List<String> asked = List.copyOf(askedTickets);
        askedTickets.clear();
        return asked;
    }

    /** 앱 푸시 요청 하나를 보낼 때마다 할 일 */
    public void onSend(Runnable action) {
        onSend = action;
    }

    /** 보내는 코드가 예외를 던지는 상황 */
    public void breakDown() {
        broken = true;
    }

    /** 지금까지 보낸 푸시를 모두 꺼냄 */
    public List<Sent> takeAll() {
        List<Sent> all = new ArrayList<>();
        sent.drainTo(all);
        return all;
    }

    /** 뒤에서 보내는 푸시 하나를 도착할 때까지 기다려 꺼냄 */
    public Sent take() throws InterruptedException {
        Sent next = sent.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        assertThat(next).as("푸시가 오지 않음").isNotNull();
        return next;
    }

    public void clear() {
        sent.clear();
        answers.clear();
        receipts.clear();
        askedTickets.clear();
        broken = false;
        onSend = () -> { };
    }
}
