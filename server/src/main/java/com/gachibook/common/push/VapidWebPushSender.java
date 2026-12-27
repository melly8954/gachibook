package com.gachibook.common.push;

import com.zerodeplibs.webpush.PushSubscription;
import com.zerodeplibs.webpush.VAPIDKeyPair;
import com.zerodeplibs.webpush.VAPIDKeyPairs;
import com.zerodeplibs.webpush.httpclient.StandardHttpClientRequestPreparer;
import com.zerodeplibs.webpush.key.PrivateKeySources;
import com.zerodeplibs.webpush.key.PublicKeySources;
import java.math.BigInteger;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPrivateKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

/** 브라우저의 푸시 서버로 직접 보내는 구현 (009 research R8) */
@Component
@ConditionalOnProperty(name = "gachibook.push.web.type", havingValue = "webpush")
@EnableConfigurationProperties(PushProperties.class)
class VapidWebPushSender implements WebPushSender {

    static final Duration RESPONSE_TIMEOUT = Duration.ofSeconds(10);
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    // 서명은 24시간까지만 유효하게 만들 수 있음(RFC 8292)
    private static final Duration SIGNATURE_LIFETIME = Duration.ofHours(12);
    // 1시간이 지난 알림은 보내지 않으므로(009 research R6) 푸시 서버도 그만큼만 보관
    private static final long KEEP_HOURS = 1;

    private final HttpClient client;
    private final VAPIDKeyPair keys;
    private final String subject;
    private final Clock clock;
    private final Duration responseTimeout;

    @Autowired
    VapidWebPushSender(PushProperties properties, Clock clock) {
        this(properties, clock, RESPONSE_TIMEOUT);
    }

    VapidWebPushSender(PushProperties properties, Clock clock, Duration responseTimeout) {
        PushProperties.Web web = properties.web();
        if (!StringUtils.hasText(web.vapidPublicKey()) || !StringUtils.hasText(web.vapidPrivateKey())
                || !StringUtils.hasText(web.vapidSubject())) {
            throw new IllegalStateException(
                    "환경 변수 VAPID_PUBLIC_KEY, VAPID_PRIVATE_KEY, VAPID_SUBJECT를 넣어야 한다");
        }
        this.keys = keyPair(web);
        this.subject = web.vapidSubject();
        this.clock = clock;
        this.responseTimeout = responseTimeout;
        // 허용한 서버가 다른 주소로 돌리면 서버 안쪽으로 요청이 갈 수 있어 따르지 않음 (009 research R8)
        this.client = HttpClient.newBuilder().connectTimeout(CONNECT_TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }

    // web-push 도구가 만드는 개인 키는 감싸지 않은 32바이트 값이라 라이브러리가 바로 읽지 못함
    private static VAPIDKeyPair keyPair(PushProperties.Web web) {
        try {
            AlgorithmParameters curve = AlgorithmParameters.getInstance("EC");
            curve.init(new ECGenParameterSpec("secp256r1"));
            ECPrivateKey privateKey = (ECPrivateKey) KeyFactory.getInstance("EC").generatePrivate(new ECPrivateKeySpec(
                    new BigInteger(1, Base64.getUrlDecoder().decode(web.vapidPrivateKey())),
                    curve.getParameterSpec(ECParameterSpec.class)));
            var publicKey = PublicKeySources.ofUncompressedBytes(Base64.getUrlDecoder().decode(web.vapidPublicKey()));
            if (!isPair(privateKey, publicKey.extract())) {
                throw new IllegalStateException("VAPID_PUBLIC_KEY와 VAPID_PRIVATE_KEY가 짝이 아니다");
            }
            return VAPIDKeyPairs.of(PrivateKeySources.ofECPrivateKey(privateKey), publicKey);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            // 원래 예외의 문장에 키가 들어 있을 수 있어 버림
            throw new IllegalStateException("VAPID 키를 읽을 수 없다: " + e.getClass().getSimpleName());
        }
    }

    private static boolean isPair(ECPrivateKey privateKey, PublicKey publicKey) throws GeneralSecurityException {
        byte[] sample = {1};
        Signature signature = Signature.getInstance("SHA256withECDSA");
        signature.initSign(privateKey);
        signature.update(sample);
        byte[] signed = signature.sign();
        signature.initVerify(publicKey);
        signature.update(sample);
        return signature.verify(signed);
    }

    @Override
    public PushResult send(Subscription subscription, PushContent content) {
        HttpRequest request;
        try {
            request = request(subscription, content);
        } catch (RuntimeException e) {
            // 구독의 키나 주소가 잘못되어 다시 보내도 같음
            return PushResult.rejected(e.getClass().getSimpleName());
        }
        CompletableFuture<HttpResponse<Void>> response =
                client.sendAsync(request, HttpResponse.BodyHandlers.discarding());
        try {
            return result(response.get(responseTimeout.toMillis(), TimeUnit.MILLISECONDS).statusCode());
        } catch (ExecutionException e) {
            return PushResult.retry(e.getCause().getClass().getSimpleName());
        } catch (TimeoutException e) {
            response.cancel(true);
            return PushResult.retry("응답 시간 초과");
        } catch (InterruptedException e) {
            response.cancel(true);
            Thread.currentThread().interrupt();
            return PushResult.retry("중단");
        }
    }

    private HttpRequest request(Subscription subscription, PushContent content) {
        PushSubscription.Keys subscriptionKeys = new PushSubscription.Keys();
        subscriptionKeys.setP256dh(subscription.p256dh());
        subscriptionKeys.setAuth(subscription.auth());
        PushSubscription target = new PushSubscription();
        target.setEndpoint(subscription.endpoint());
        target.setKeys(subscriptionKeys);
        // 암호화 객체는 스레드가 함께 쓸 수 없어 보낼 때마다 새로 만듦
        return StandardHttpClientRequestPreparer.getBuilder().pushSubscription(target)
                .vapidJWTExpirationTime(clock.instant().plus(SIGNATURE_LIFETIME)).vapidJWTSubject(subject)
                .pushMessage(JsonMapper.shared().writeValueAsString(content)).ttl(KEEP_HOURS, TimeUnit.HOURS)
                .build(keys).toRequest();
    }

    private static PushResult result(int status) {
        String reason = String.valueOf(status);
        if (status / 100 == 2) {
            return PushResult.sent(null);
        }
        if (status == 404 || status == 410) {
            return PushResult.gone(reason);
        }
        return status == 429 || status >= 500 ? PushResult.retry(reason) : PushResult.rejected(reason);
    }
}
