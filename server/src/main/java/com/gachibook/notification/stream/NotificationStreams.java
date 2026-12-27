package com.gachibook.notification.stream;

import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.notification.core.Inbox;
import com.gachibook.notification.core.NotificationSaved;
import com.gachibook.notification.inbox.NotificationInbox;
import com.gachibook.notification.inbox.UnreadCount;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * 화면을 보는 회원과의 실시간 연결 목록 (009 FR-006, research R9)
 *
 * <p>이 서버에 연결된 화면에만 보낸다. 느린 연결이 요청을 붙잡지 않게, 보내는 일은 모두 전용 스레드 하나가 차례로 한다.
 */
@Component
public class NotificationStreams implements SmartLifecycle {

    private static final Logger log = LoggerFactory.getLogger(NotificationStreams.class);

    private static final int MAX_PER_MEMBER = 10;
    // 웹 서버의 전달 단계는 30초 동안 조용한 연결을 끊음 (009 research R9)
    private static final Duration KEEP_ALIVE = Duration.ofSeconds(15);
    private static final Duration SESSION_CHECK = Duration.ofMinutes(1);

    private record Connection(long memberId, UUID sessionId, Inbox inbox, SseEmitter emitter) {
    }

    private final NotificationInbox notifications;
    private final MemberSessionService sessions;
    private final boolean scheduled;
    // 회원마다 오래된 순서
    private final Map<Long, List<Connection>> connections = new HashMap<>();
    // 멈췄다가 다시 시작할 수 있어 시작할 때마다 새로 만듦. 시작하기 전에는 null
    private volatile ScheduledExecutorService sender;
    private volatile boolean running;

    public NotificationStreams(NotificationInbox notifications, MemberSessionService sessions,
            @Value("${gachibook.scheduling.enabled:true}") boolean scheduled) {
        this.notifications = notifications;
        this.sessions = sessions;
        this.scheduled = scheduled;
    }

    @Override
    public synchronized void start() {
        if (running) {
            return;
        }
        sender = Executors.newSingleThreadScheduledExecutor(
                Thread.ofPlatform().name("notification-stream").factory());
        running = true;
        if (scheduled) {
            repeat(this::keepAlive, KEEP_ALIVE);
            repeat(this::closeEnded, SESSION_CHECK);
        }
    }

    private void repeat(Runnable task, Duration interval) {
        sender.scheduleWithFixedDelay(() -> runSafely(task), interval.toMillis(), interval.toMillis(),
                TimeUnit.MILLISECONDS);
    }

    // 끝나지 않는 응답이 남아 있으면 웹 서버가 끝나기를 기다리므로 먼저 모두 끊음
    @Override
    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        sender.shutdown();
        all().forEach(this::disconnect);
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    /** 새 연결. 안 읽은 수를 먼저 보내고, 회원의 연결이 너무 많으면 가장 오래된 것을 끊는다 */
    public SseEmitter open(long memberId, UUID sessionId, Inbox inbox) {
        SseEmitter emitter = new SseEmitter(0L);
        Connection connection = new Connection(memberId, sessionId, inbox, emitter);
        emitter.onCompletion(() -> remove(connection));
        emitter.onTimeout(() -> remove(connection));
        emitter.onError(e -> remove(connection));
        if (!running) {
            emitter.complete();
            return emitter;
        }
        List<Connection> pushedOut = add(connection);
        later(() -> {
            pushedOut.forEach(this::disconnect);
            try {
                send(connection, event("connected", new UnreadCount(notifications.countUnread(memberId, inbox))));
            } catch (RuntimeException e) {
                // 수를 모른 채 열어 두지 않고 화면이 다시 연결하게 함
                disconnect(connection);
                throw e;
            }
        });
        // 목록에 넣는 사이 멈췄으면 끊어 줄 곳이 없음
        if (!running) {
            disconnect(connection);
        }
        return emitter;
    }

    /** 커밋된 새 알림을 그 회원의 연결에 보냄 */
    @TransactionalEventListener
    public void deliver(NotificationSaved saved) {
        if (!of(saved.memberId()).isEmpty()) {
            later(() -> notifications.findArrived(saved.notificationId()).ifPresent(arrived -> {
                for (Connection connection : of(saved.memberId())) {
                    if (connection.inbox() == arrived.inbox()) {
                        send(connection, event("notification",
                                new StreamedNotification(arrived.item(), arrived.unreadCount())));
                    }
                }
            }));
        }
    }

    /** 조용한 연결이 끊기지 않게 모든 연결에 빈 줄 보내기. 이미 끊긴 연결도 이때 드러난다 */
    void keepAlive() {
        all().forEach(connection -> send(connection, SseEmitter.event().comment("")));
    }

    /** 로그인이 끝난 연결 끊기. 확인만 하므로 로그인이 연장되지 않는다 */
    void closeEnded() {
        List<Connection> open = all();
        Set<UUID> valid = sessions.findValid(open.stream().map(Connection::sessionId).distinct().toList()).keySet();
        open.stream().filter(connection -> !valid.contains(connection.sessionId())).forEach(connection -> {
            send(connection, SseEmitter.event().name("closed").data(""));
            disconnect(connection);
        });
    }

    private static SseEmitter.SseEventBuilder event(String name, Object data) {
        return SseEmitter.event().name(name).data(data, MediaType.APPLICATION_JSON);
    }

    private void send(Connection connection, SseEmitter.SseEventBuilder event) {
        try {
            connection.emitter().send(event);
        } catch (IOException | IllegalStateException e) {
            // 화면이 먼저 끊은 연결. 응답을 끝내는 일은 웹 서버가 함
            remove(connection);
        }
    }

    private void disconnect(Connection connection) {
        remove(connection);
        connection.emitter().complete();
    }

    private void later(Runnable task) {
        try {
            sender.execute(() -> runSafely(task));
        } catch (RejectedExecutionException e) {
            log.debug("서버를 끄는 중이라 실시간 알림을 보내지 않음");
        }
    }

    private static void runSafely(Runnable task) {
        try {
            task.run();
        } catch (RuntimeException e) {
            // DB 오류의 문장에 알림의 문구가 들어 있을 수 있어 종류만 남김
            log.warn("실시간 알림을 보내지 못함: {}", e.getClass().getName());
        }
    }

    /** @return 한도를 넘어 밀려난 연결 */
    private List<Connection> add(Connection connection) {
        synchronized (connections) {
            List<Connection> own = connections.computeIfAbsent(connection.memberId(), id -> new ArrayList<>());
            own.add(connection);
            List<Connection> oldest = own.subList(0, Math.max(0, own.size() - MAX_PER_MEMBER));
            List<Connection> pushedOut = List.copyOf(oldest);
            oldest.clear();
            return pushedOut;
        }
    }

    private void remove(Connection connection) {
        synchronized (connections) {
            List<Connection> own = connections.get(connection.memberId());
            if (own != null && own.remove(connection) && own.isEmpty()) {
                connections.remove(connection.memberId());
            }
        }
    }

    private List<Connection> of(long memberId) {
        synchronized (connections) {
            return List.copyOf(connections.getOrDefault(memberId, List.of()));
        }
    }

    private List<Connection> all() {
        synchronized (connections) {
            return connections.values().stream().flatMap(List::stream).toList();
        }
    }
}
