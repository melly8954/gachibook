package com.gachibook.notification.delivery;

import com.gachibook.common.push.PushContent;
import com.gachibook.common.push.PushResult;
import com.gachibook.member.auth.MemberSessionService;
import com.gachibook.notification.delivery.PushDeliveryRepository.Due;
import com.gachibook.notification.delivery.PushDeliveryRepository.Ticket;
import com.gachibook.notification.delivery.PushDeliveryRepository.Waiting;
import com.gachibook.notification.device.NotificationDevice;
import com.gachibook.notification.device.NotificationDeviceRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * 보낼 푸시의 대기열 (009 research R5, R6, R7)
 *
 * <p>메서드마다 짧은 트랜잭션이다. 외부로 보내는 일은 메서드 사이에서 한다.
 */
@Component
@Transactional
class PushQueue {

    /** @param handled 집은 수. 보내지 않고 끝낸 것까지 센다 */
    record Claimed(int handled, List<PushDelivery> deliveries) {
    }

    private static final int EXPAND_SIZE = 100;
    // 보내던 서버가 꺼졌을 때 다시 집을 때까지의 시간. 한 번에 집은 것을 모두 보내는 시간보다 길어야 함
    private static final Duration HOLD = Duration.ofMinutes(2);
    private static final Duration LIFETIME = Duration.ofHours(1);
    private static final List<Duration> RETRY_INTERVALS = List.of(Duration.ofSeconds(10), Duration.ofSeconds(30),
            Duration.ofMinutes(2), Duration.ofMinutes(10), Duration.ofMinutes(30));
    private static final Duration RECEIPT_DELAY = Duration.ofMinutes(15);
    // Expo는 영수증을 하루만 보관
    private static final Duration RECEIPT_LIFETIME = Duration.ofDays(1);

    private final PushDeliveryRepository deliveries;
    private final NotificationDeviceRepository devices;
    private final MemberSessionService sessions;
    private final Clock clock;

    PushQueue(PushDeliveryRepository deliveries, NotificationDeviceRepository devices, MemberSessionService sessions,
            Clock clock) {
        this.deliveries = deliveries;
        this.devices = devices;
        this.sessions = sessions;
        this.clock = clock;
    }

    /** 새 알림마다 받을 기기의 발송 행 만들기. 처리한 알림의 수를 돌려준다 */
    int expand() {
        List<Waiting> waiting = deliveries.lockWaiting(EXPAND_SIZE);
        if (waiting.isEmpty()) {
            return 0;
        }
        Instant now = clock.instant();
        List<NotificationDevice> found = devices.findByMemberIds(
                waiting.stream().map(Waiting::memberId).distinct().toList());
        Map<UUID, Long> owners = findOwners(found);
        for (Waiting notification : waiting) {
            for (NotificationDevice device : found) {
                if (isOwnedBy(owners, device, notification.memberId())
                        && device.channel().receives(notification.inbox())) {
                    deliveries.create(notification.id(), device.id(), now);
                }
            }
        }
        deliveries.markQueued(waiting.stream().map(Waiting::id).toList());
        return waiting.size();
    }

    /** 보낼 때가 된 것을 집기. 너무 늦었거나 받을 기기가 아니게 된 것은 보내지 않고 끝낸다 */
    Claimed claim(PushRoute route, int size) {
        Instant now = clock.instant();
        List<Due> due = deliveries.lockDue(route, now, size);
        if (due.isEmpty()) {
            return new Claimed(0, List.of());
        }
        Map<Long, NotificationDevice> found = devices.findByIds(due.stream().map(Due::deviceId).distinct().toList())
                .stream().collect(Collectors.toMap(NotificationDevice::id, Function.identity()));
        Map<UUID, Long> owners = findOwners(found.values().stream().toList());
        List<Long> expired = new ArrayList<>();
        List<Long> skipped = new ArrayList<>();
        List<PushDelivery> claimed = new ArrayList<>();
        for (Due row : due) {
            NotificationDevice device = found.get(row.deviceId());
            if (!row.notifiedAt().plus(LIFETIME).isAfter(now)) {
                expired.add(row.id());
            } else if (device == null || !isOwnedBy(owners, device, row.memberId())) {
                skipped.add(row.id());
            } else {
                claimed.add(new PushDelivery(row.id(), device.id(), row.attempts() + 1, device.address(),
                        device.p256dh(), device.auth(), contentOf(row)));
            }
        }
        if (!expired.isEmpty()) {
            deliveries.close(expired, "EXPIRED");
        }
        if (!skipped.isEmpty()) {
            deliveries.close(skipped, "SKIPPED");
        }
        if (!claimed.isEmpty()) {
            deliveries.startAttempt(claimed.stream().map(PushDelivery::id).toList(), now.plus(HOLD));
        }
        return new Claimed(due.size(), claimed);
    }

    /** 보낸 결과 적기. 없어진 기기는 등록을 지운다 */
    void finish(Map<PushDelivery, PushResult> results) {
        Instant now = clock.instant();
        List<Long> gone = new ArrayList<>();
        results.forEach((delivery, result) -> {
            switch (result.status()) {
                case SENT -> deliveries.markSent(delivery, result.ticketId(),
                        result.ticketId() == null ? null : now.plus(RECEIPT_DELAY));
                case RETRY -> retry(delivery, now);
                case REJECTED -> deliveries.markFailed(delivery);
                case GONE -> {
                    deliveries.markFailed(delivery);
                    gone.add(delivery.deviceId());
                }
            }
        });
        deleteDevices(gone);
    }

    private void retry(PushDelivery delivery, Instant now) {
        if (delivery.attempt() > RETRY_INTERVALS.size()) {
            deliveries.markFailed(delivery);
        } else {
            deliveries.retryAt(delivery, now.plus(RETRY_INTERVALS.get(delivery.attempt() - 1)));
        }
    }

    /** 다음에 보낼 시각. 기다리는 것이 없으면 비어 있다 */
    @Transactional(readOnly = true)
    Optional<Instant> findNextAttempt(PushRoute route) {
        return deliveries.findNextAttempt(route);
    }

    /** 외부가 접수한 지 15분이 지나 도착을 확인할 것 */
    @Transactional(readOnly = true)
    List<Ticket> findReceiptDue(int size) {
        return deliveries.findReceiptDue(clock.instant(), size);
    }

    /** @param receipts 접수 번호마다의 결과. 없는 번호는 나중에 다시 묻고, 하루가 지났으면 그만둔다 */
    void finishReceipts(List<Ticket> asked, Map<String, PushResult> receipts) {
        Instant now = clock.instant();
        List<Long> closed = new ArrayList<>();
        List<Long> postponed = new ArrayList<>();
        List<Long> failed = new ArrayList<>();
        List<Long> gone = new ArrayList<>();
        for (Ticket ticket : asked) {
            PushResult receipt = receipts.get(ticket.ticketId());
            if (receipt == null) {
                boolean tooLate = !ticket.createdAt().plus(RECEIPT_LIFETIME).isAfter(now);
                (tooLate ? closed : postponed).add(ticket.id());
            } else if (receipt.status() == PushResult.Status.SENT) {
                closed.add(ticket.id());
            } else {
                failed.add(ticket.id());
                if (receipt.status() == PushResult.Status.GONE) {
                    gone.add(ticket.deviceId());
                }
            }
        }
        if (!closed.isEmpty()) {
            deliveries.closeReceipts(closed);
        }
        if (!postponed.isEmpty()) {
            deliveries.postponeReceipts(postponed, now.plus(RECEIPT_DELAY));
        }
        if (!failed.isEmpty()) {
            deliveries.failReceipts(failed);
        }
        deleteDevices(gone);
    }

    private void deleteDevices(List<Long> ids) {
        if (!ids.isEmpty()) {
            devices.deleteByIds(ids);
        }
    }

    private Map<UUID, Long> findOwners(List<NotificationDevice> found) {
        return sessions.findValid(found.stream().map(NotificationDevice::sessionId).distinct().toList());
    }

    // 기다리는 사이 로그인이 끝나거나 다른 회원의 기기가 될 수 있음 (009 research R5)
    private static boolean isOwnedBy(Map<UUID, Long> owners, NotificationDevice device, long memberId) {
        Long owner = owners.get(device.sessionId());
        return owner != null && owner == memberId;
    }

    private static PushContent contentOf(Due row) {
        String body = row.detail() == null ? row.message() : row.message() + "\n" + row.detail();
        return new PushContent(row.notificationId(), row.kind().getPushTitle(), body, row.targetPath());
    }
}
