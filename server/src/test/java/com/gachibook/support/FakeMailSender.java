package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.mail.Mail;
import com.gachibook.common.mail.MailSendException;
import com.gachibook.common.mail.MailSender;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** 보낸 메일을 모아 두는 가짜 */
public class FakeMailSender implements MailSender {

    private static final long TIMEOUT_SECONDS = 10;

    private final BlockingQueue<Mail> sent = new LinkedBlockingQueue<>();
    // 서버의 요청 스레드가 읽는 값
    private volatile boolean failing;
    private volatile CountDownLatch held = new CountDownLatch(0);

    @Override
    public void send(Mail mail) {
        try {
            held.await(TIMEOUT_SECONDS, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (failing) {
            throw new MailSendException("시험용 실패");
        }
        sent.add(mail);
    }

    /** 다음 메일부터 보내지 못하는 상황으로 바꾸거나 되돌림 */
    public void setFailing(boolean failing) {
        this.failing = failing;
    }

    /** 메일 서버가 응답하지 않는 상황으로 바꿈. {@link #resume}까지 보내는 쪽이 기다린다 */
    public void hold() {
        held = new CountDownLatch(1);
    }

    public void resume() {
        held.countDown();
    }

    /** 가장 먼저 보낸 메일을 꺼냄. 뒤에서 보내는 메일이면 도착할 때까지 기다린다 */
    public Mail take() {
        try {
            Mail mail = sent.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertThat(mail).as("메일이 오지 않음").isNotNull();
            return mail;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    /** 아직 꺼내지 않은 메일 */
    public List<Mail> pending() {
        return List.copyOf(sent);
    }

    public void clear() {
        resume();
        sent.clear();
        failing = false;
    }
}
