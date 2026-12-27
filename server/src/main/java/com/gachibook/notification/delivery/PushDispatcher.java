package com.gachibook.notification.delivery;

import com.gachibook.common.push.AppPushSender;
import com.gachibook.common.push.AppPushSender.AppPush;
import com.gachibook.common.push.PushResult;
import com.gachibook.common.push.PushResult.Status;
import com.gachibook.common.push.WebPushSender;
import com.gachibook.common.push.WebPushSender.Subscription;
import com.gachibook.notification.core.NotificationSaved;
import com.gachibook.notification.delivery.PushQueue.Claimed;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 푸시 발송기 (009 research R6)
 *
 * <p>앱 푸시와 브라우저 알림마다 전용 스레드 하나로 돈다. 외부를 부르는 동안에는 트랜잭션을 열지 않는다. 행을 잠가 나누므로 서버가
 * 여러 대여도 ShedLock 없이 겹치지 않는다. {@code gachibook.scheduling.enabled}가 거짓이면 스스로 돌지 않는다.
 */
@Component
public class PushDispatcher implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(PushDispatcher.class);

    private static final int WEB_CLAIM_SIZE = 20;
    private static final int WEB_THREADS = 8;
    // 깨우기를 놓치거나 다른 서버가 저장한 알림을 집는 간격
    private static final Duration IDLE = Duration.ofSeconds(20);
    // 다른 서버가 잠근 행만 남았을 때 쉬지 않고 되풀이하지 않기 위한 간격
    private static final Duration MIN_WAIT = Duration.ofSeconds(1);
    // 외부 호출 하나가 끝나는 시간보다 길게 둠
    private static final long STOP_WAIT_MILLIS = 15_000;

    private final PushQueue queue;
    private final AppPushSender apps;
    private final WebPushSender browsers;
    private final Clock clock;
    private final boolean enabled;
    private final Map<PushRoute, Semaphore> signals = new EnumMap<>(PushRoute.class);
    private final List<Thread> threads = new ArrayList<>();
    private final ExecutorService webExecutor = Executors.newFixedThreadPool(WEB_THREADS,
            Thread.ofPlatform().name("web-push-", 0).factory());
    private volatile boolean running;

    public PushDispatcher(PushQueue queue, AppPushSender apps, WebPushSender browsers, Clock clock,
            @Value("${gachibook.scheduling.enabled:true}") boolean enabled) {
        this.queue = queue;
        this.apps = apps;
        this.browsers = browsers;
        this.clock = clock;
        this.enabled = enabled;
        for (PushRoute route : PushRoute.values()) {
            signals.put(route, new Semaphore(0));
        }
    }

    @Override
    public synchronized void start() {
        if (!enabled || running) {
            return;
        }
        running = true;
        for (PushRoute route : PushRoute.values()) {
            threads.add(Thread.ofPlatform().name("push-" + route.name().toLowerCase()).start(() -> loop(route)));
        }
    }

    @Override
    public synchronized void stop() {
        running = false;
        signals.values().forEach(Semaphore::release);
        try {
            for (Thread thread : threads) {
                thread.join(STOP_WAIT_MILLIS);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        threads.clear();
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @PreDestroy
    void shutdown() {
        webExecutor.shutdownNow();
    }

    /** 커밋된 새 알림을 바로 보내게 깨움 */
    @TransactionalEventListener
    public void wake(NotificationSaved saved) {
        signals.values().forEach(Semaphore::release);
    }

    private void loop(PushRoute route) {
        Semaphore signal = signals.get(route);
        while (running) {
            signal.drainPermits();
            Duration wait = IDLE;
            try {
                dispatch(route, () -> running);
                wait = untilNext(route);
            } catch (RuntimeException e) {
                // DB 오류의 문장에 알림의 문구가 들어 있을 수 있어 종류만 남김
                log.error("푸시 발송을 멈추고 잠시 뒤 다시 시작함: {}", e.getClass().getName());
            }
            try {
                signal.tryAcquire(wait.toMillis(), TimeUnit.MILLISECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    private Duration untilNext(PushRoute route) {
        Duration next = queue.findNextAttempt(route).map(at -> Duration.between(clock.instant(), at)).orElse(IDLE);
        if (next.compareTo(MIN_WAIT) < 0) {
            return MIN_WAIT;
        }
        return next.compareTo(IDLE) < 0 ? next : IDLE;
    }

    /** 지금 보낼 수 있는 것을 모두 보내기 */
    void dispatch(PushRoute route) {
        dispatch(route, () -> true);
    }

    private void dispatch(PushRoute route, BooleanSupplier goingOn) {
        int size = route == PushRoute.APP ? AppPushSender.MAX_MESSAGES : WEB_CLAIM_SIZE;
        int expanded;
        Claimed claimed;
        // 공지의 발송 행을 모두 만들 때까지 다른 알림이 기다리지 않게, 만들기와 보내기를 번갈아 함 (009 quickstart 4장)
        do {
            if (!goingOn.getAsBoolean()) {
                return;
            }
            expanded = queue.expand();
            if (expanded > 0) {
                // 다른 길로 보낼 발송 행도 함께 만들었으므로 그쪽도 깨움
                Arrays.stream(PushRoute.values()).filter(other -> other != route)
                        .forEach(other -> signals.get(other).release());
            }
            claimed = queue.claim(route, size);
            if (!claimed.deliveries().isEmpty()) {
                Map<PushDelivery, PushResult> results = route == PushRoute.APP
                        ? sendToApps(claimed.deliveries()) : sendToBrowsers(claimed.deliveries());
                results.forEach(PushDispatcher::logFailure);
                queue.finish(results);
            }
        } while (expanded > 0 || claimed.handled() == size);
    }

    private Map<PushDelivery, PushResult> sendToApps(List<PushDelivery> deliveries) {
        List<PushResult> sent;
        try {
            sent = apps.send(deliveries.stream().map(one -> new AppPush(one.address(), one.content())).toList());
        } catch (RuntimeException e) {
            sent = Collections.nCopies(deliveries.size(), unexpected(e));
        }
        Map<PushDelivery, PushResult> results = new LinkedHashMap<>();
        for (int i = 0; i < deliveries.size(); i++) {
            results.put(deliveries.get(i), sent.get(i));
        }
        return results;
    }

    private Map<PushDelivery, PushResult> sendToBrowsers(List<PushDelivery> deliveries) {
        Map<PushDelivery, CompletableFuture<PushResult>> sending = new LinkedHashMap<>();
        deliveries.forEach(one -> sending.put(one,
                CompletableFuture.supplyAsync(() -> sendToBrowser(one), webExecutor)));
        Map<PushDelivery, PushResult> results = new LinkedHashMap<>();
        sending.forEach((delivery, result) -> results.put(delivery, result.join()));
        return results;
    }

    private PushResult sendToBrowser(PushDelivery delivery) {
        try {
            return browsers.send(new Subscription(delivery.address(), delivery.p256dh(), delivery.auth()),
                    delivery.content());
        } catch (RuntimeException e) {
            return unexpected(e);
        }
    }

    // 예외의 문장에 토큰이나 문구가 들어 있을 수 있어 종류만 남김
    private static PushResult unexpected(RuntimeException e) {
        return PushResult.retry(e.getClass().getSimpleName());
    }

    private static void logFailure(PushDelivery delivery, PushResult result) {
        if (result.status() != Status.SENT) {
            log.warn("푸시 실패: 알림 {}, 기기 {}, {}번째, {}", delivery.content().notificationId(), delivery.deviceId(),
                    delivery.attempt(), result.reason());
        }
    }
}
