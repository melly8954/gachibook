package com.gachibook.common.push;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.push.PushResult.Status;
import com.gachibook.common.push.WebPushSender.Subscription;
import com.gachibook.support.ConcurrentRequests;
import com.gachibook.support.FakePushServer;
import java.io.IOException;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPrivateKey;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPoint;
import java.security.spec.ECPrivateKeySpec;
import java.security.spec.ECPublicKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.stream.IntStream;
import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 브라우저 알림의 암호화, 서명, 응답 처리 (009 research R8) */
class WebPushSenderTest {

    private static final Instant NOW = Instant.parse("2027-01-05T03:00:00Z");
    private static final PushContent CONTENT = new PushContent(7, "예약 확정", "4주 도자기 정규반\n\"사유\"", "/bookings/3");

    // RFC 8291 부록 A의 예시 값
    private static final String UA_PRIVATE = "q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94"; // gitleaks:allow
    private static final String UA_PUBLIC =
            "BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4";
    private static final String AUTH = "BTBZMqHH6r4Tts7J_aSIgg"; // gitleaks:allow
    private static final String RFC_MESSAGE = "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIg"
            + "Dll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPTpK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNW"
            + "QexSgSxsj_Qulcy4a-fN";

    private FakePushServer server;
    private KeyPair vapid;
    private PushProperties properties;

    @BeforeEach
    void start() throws Exception {
        server = new FakePushServer();
        server.answer(201);
        KeyPairGenerator keys = KeyPairGenerator.getInstance("EC");
        keys.initialize(new ECGenParameterSpec("secp256r1"));
        vapid = keys.generateKeyPair();
        properties = new PushProperties(null, new PushProperties.Web(encode(uncompressed((ECPublicKey) vapid.getPublic())),
                encode(fixed(((ECPrivateKey) vapid.getPrivate()).getS())), "mailto:push@gachibook.example", List.of()));
    }

    @AfterEach
    void stop() {
        server.close();
    }

    private VapidWebPushSender sender(Duration timeout) {
        return new VapidWebPushSender(properties, Clock.fixed(NOW, ZoneOffset.UTC), timeout);
    }

    private PushResult send() {
        return sender(Duration.ofSeconds(5)).send(subscription(), CONTENT);
    }

    private Subscription subscription() {
        return new Subscription(server.url() + "/push/abc", UA_PUBLIC, AUTH);
    }

    @Test
    void 받는_브라우저만_풀_수_있게_암호화한다() throws Exception {
        // 아래에서 쓰는 해독이 표준과 같은지 먼저 확인
        assertThat(new String(decrypt(decode(RFC_MESSAGE)), StandardCharsets.UTF_8))
                .isEqualTo("When I grow up, I want to be a watermelon");

        assertThat(send().status()).isEqualTo(Status.SENT);

        FakePushServer.Received request = server.received().getFirst();
        assertThat(request.request()).isEqualTo("POST /push/abc");
        assertThat(request.headers().getFirst("Content-Encoding")).isEqualTo("aes128gcm");
        assertThat(request.headers().getFirst("TTL")).isEqualTo("3600");
        JsonNode content = JsonMapper.shared().readTree(decrypt(request.body()));
        assertThat(content.propertyNames()).containsExactlyInAnyOrder("notificationId", "title", "body", "path");
        assertThat(content.get("notificationId").asLong()).isEqualTo(7);
        assertThat(content.get("title").asString()).isEqualTo("예약 확정");
        assertThat(content.get("body").asString()).isEqualTo(CONTENT.body());
        assertThat(content.get("path").asString()).isEqualTo("/bookings/3");
    }

    @Test
    void 서버의_키로_서명한다() throws Exception {
        send();

        String authorization = server.received().getFirst().headers().getFirst("Authorization");
        assertThat(authorization).startsWith("vapid t=").endsWith("k=" + properties.web().vapidPublicKey());
        String[] jwt = authorization.substring("vapid t=".length(), authorization.indexOf(',')).split("\\.");
        Signature signature = Signature.getInstance("SHA256withECDSAinP1363Format");
        signature.initVerify(vapid.getPublic());
        signature.update((jwt[0] + "." + jwt[1]).getBytes(StandardCharsets.US_ASCII));
        assertThat(signature.verify(decode(jwt[2]))).isTrue();
        JsonNode claims = JsonMapper.shared().readTree(decode(jwt[1]));
        assertThat(claims.get("aud").asString()).isEqualTo(server.url());
        assertThat(claims.get("sub").asString()).isEqualTo("mailto:push@gachibook.example");
        // 표준은 24시간까지만 받음
        assertThat(Instant.ofEpochSecond(claims.get("exp").asLong())).isBetween(NOW.plus(Duration.ofHours(1)),
                NOW.plus(Duration.ofHours(23)));
    }

    // 라이브러리의 암호화 객체는 여러 스레드가 함께 쓸 수 없음
    @Test
    void 여러_스레드가_함께_보내도_모두_풀린다() throws Exception {
        VapidWebPushSender sender = sender(Duration.ofSeconds(5));
        ConcurrentRequests.together(IntStream.range(0, 8)
                .<Callable<Void>>mapToObj(thread -> () -> {
                    for (int i = 0; i < 25; i++) {
                        sender.send(subscription(), CONTENT);
                    }
                    return null;
                }).toList());

        assertThat(server.received()).hasSize(200);
        for (FakePushServer.Received request : server.received()) {
            assertThat(JsonMapper.shared().readTree(decrypt(request.body())).get("notificationId").asLong())
                    .isEqualTo(7);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 410})
    void 구독이_없어졌으면_기기가_없어진_것이다(int status) {
        server.answer(status);

        assertThat(send().status()).isEqualTo(Status.GONE);
    }

    @ParameterizedTest
    @ValueSource(ints = {429, 500, 503})
    void 바쁘거나_고장_난_서버면_다시_보낸다(int status) {
        server.answer(status);

        assertThat(send().status()).isEqualTo(Status.RETRY);
    }

    @ParameterizedTest
    @ValueSource(ints = {400, 401, 403, 413})
    void 요청이_거절되면_다시_보내지_않는다(int status) {
        server.answer(status);

        assertThat(send().status()).isEqualTo(Status.REJECTED);
    }

    @Test
    void 다른_주소로_옮기라는_응답을_따르지_않는다() throws IOException {
        try (FakePushServer other = new FakePushServer()) {
            server.redirectTo(other.url() + "/inside");

            assertThat(send().status()).isEqualTo(Status.REJECTED);
            assertThat(other.received()).isEmpty();
        }
    }

    @Test
    void 답이_늦거나_연결할_수_없으면_다시_보낸다() {
        server.hang();
        assertThat(sender(Duration.ofMillis(300)).send(subscription(), CONTENT).status()).isEqualTo(Status.RETRY);
        server.close();
        assertThat(send().status()).isEqualTo(Status.RETRY);
        assertThat(VapidWebPushSender.RESPONSE_TIMEOUT).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void 보내는_방법을_정하지_않으면_뜨지_않고_webpush는_키가_모두_있어야_뜬다() {
        ApplicationContextRunner contexts = new ApplicationContextRunner().withUserConfiguration(PushUser.class);

        contexts.run(context -> assertThat(context).hasFailed());
        contexts.withPropertyValues("gachibook.push.web.type=log")
                .run(context -> assertThat(context).hasSingleBean(LogWebPushSender.class));
        ApplicationContextRunner webpush = contexts.withPropertyValues("gachibook.push.web.type=webpush",
                "gachibook.push.web.vapid-public-key=" + properties.web().vapidPublicKey(),
                "gachibook.push.web.vapid-private-key=" + properties.web().vapidPrivateKey());
        webpush.run(context -> assertThat(context).hasFailed());
        webpush.withPropertyValues("gachibook.push.web.vapid-subject=mailto:a@b.example")
                .run(context -> assertThat(context).hasSingleBean(VapidWebPushSender.class));
        webpush.withPropertyValues("gachibook.push.web.vapid-subject=mailto:a@b.example",
                        "gachibook.push.web.vapid-public-key=" + UA_PUBLIC)
                .run(context -> assertThat(context).as("짝이 맞지 않는 키").hasFailed());
    }

    @Test
    void 문자열로_바꿔도_주소와_키와_문구가_없다() {
        assertThat(subscription() + CONTENT.toString() + properties).doesNotContain("push/abc", UA_PUBLIC, AUTH, "도자기",
                properties.web().vapidPrivateKey());
    }

    // RFC 8291 3장과 RFC 8188 2장
    private static byte[] decrypt(byte[] message) throws GeneralSecurityException {
        byte[] salt = Arrays.copyOfRange(message, 0, 16);
        int keyLength = message[20];
        byte[] serverPublic = Arrays.copyOfRange(message, 21, 21 + keyLength);
        byte[] encrypted = Arrays.copyOfRange(message, 21 + keyLength, message.length);
        AlgorithmParameters parameters = AlgorithmParameters.getInstance("EC");
        parameters.init(new ECGenParameterSpec("secp256r1"));
        ECParameterSpec curve = parameters.getParameterSpec(ECParameterSpec.class);
        KeyFactory keys = KeyFactory.getInstance("EC");
        KeyAgreement agreement = KeyAgreement.getInstance("ECDH");
        agreement.init(keys.generatePrivate(new ECPrivateKeySpec(new BigInteger(1, decode(UA_PRIVATE)), curve)));
        agreement.doPhase(keys.generatePublic(new ECPublicKeySpec(
                new ECPoint(new BigInteger(1, Arrays.copyOfRange(serverPublic, 1, 33)),
                        new BigInteger(1, Arrays.copyOfRange(serverPublic, 33, 65))), curve)), true);
        byte[] secret = hmac(hmac(decode(AUTH), agreement.generateSecret()),
                "WebPush: info\0".getBytes(StandardCharsets.US_ASCII), decode(UA_PUBLIC), serverPublic, new byte[] {1});
        byte[] key = hmac(salt, secret);
        byte[] contentKey = hmac(key, "Content-Encoding: aes128gcm\0\1".getBytes(StandardCharsets.US_ASCII));
        byte[] nonce = hmac(key, "Content-Encoding: nonce\0\1".getBytes(StandardCharsets.US_ASCII));
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, new SecretKeySpec(contentKey, 0, 16, "AES"),
                new GCMParameterSpec(128, nonce, 0, 12));
        byte[] padded = cipher.doFinal(encrypted);
        int end = padded.length - 1;
        while (padded[end] == 0) {
            end--;
        }
        assertThat(padded[end]).isEqualTo((byte) 2);
        return Arrays.copyOf(padded, end);
    }

    private static byte[] hmac(byte[] key, byte[]... parts) throws GeneralSecurityException {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        for (byte[] part : parts) {
            mac.update(part);
        }
        return mac.doFinal();
    }

    private static byte[] uncompressed(ECPublicKey key) {
        byte[] bytes = new byte[65];
        bytes[0] = 4;
        System.arraycopy(fixed(key.getW().getAffineX()), 0, bytes, 1, 32);
        System.arraycopy(fixed(key.getW().getAffineY()), 0, bytes, 33, 32);
        return bytes;
    }

    // 앞의 0이나 부호 때문에 달라지는 길이를 32바이트로 맞춤
    private static byte[] fixed(BigInteger value) {
        byte[] bytes = value.toByteArray();
        byte[] result = new byte[32];
        int length = Math.min(bytes.length, 32);
        System.arraycopy(bytes, bytes.length - length, result, 32 - length, length);
        return result;
    }

    private static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static byte[] decode(String text) {
        return Base64.getUrlDecoder().decode(text);
    }

    @Import({LogWebPushSender.class, VapidWebPushSender.class})
    static class PushUser {

        PushUser(WebPushSender sender) {
            assertThat(sender).isNotNull();
        }

        @Bean
        static Clock clock() {
            return Clock.systemUTC();
        }
    }
}
