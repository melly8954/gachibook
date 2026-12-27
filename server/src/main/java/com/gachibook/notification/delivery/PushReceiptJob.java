package com.gachibook.notification.delivery;

import com.gachibook.common.push.AppPushSender;
import com.gachibook.common.push.PushResult;
import com.gachibook.notification.delivery.PushDeliveryRepository.Ticket;
import java.util.List;
import java.util.Map;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 앱 푸시가 기기까지 갔는지 확인하고 없어진 기기 지우기 (009 research R7) */
@Component
public class PushReceiptJob {

    private static final Logger log = LoggerFactory.getLogger(PushReceiptJob.class);

    private final PushQueue queue;
    private final AppPushSender sender;

    public PushReceiptJob(PushQueue queue, AppPushSender sender) {
        this.queue = queue;
        this.sender = sender;
    }

    /** 접수한 지 15분이 지난 것을 나눠서 모두 확인 */
    @Scheduled(cron = "${gachibook.notification.push-receipt-cron}", zone = "Asia/Seoul")
    @SchedulerLock(name = "push-receipt", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")
    public void run() {
        List<Ticket> tickets;
        do {
            tickets = queue.findReceiptDue(AppPushSender.MAX_RECEIPTS);
            if (tickets.isEmpty()) {
                return;
            }
            Map<String, PushResult> receipts = sender.findReceipts(tickets.stream().map(Ticket::ticketId).toList());
            for (Ticket ticket : tickets) {
                PushResult receipt = receipts.get(ticket.ticketId());
                if (receipt != null && receipt.status() != PushResult.Status.SENT) {
                    log.warn("푸시 실패: 발송 {}, 기기 {}, {}", ticket.id(), ticket.deviceId(), receipt.reason());
                }
            }
            queue.finishReceipts(tickets, receipts);
        } while (tickets.size() == AppPushSender.MAX_RECEIPTS);
    }
}
