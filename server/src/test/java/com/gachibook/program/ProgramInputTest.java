package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ProgramApiTestBase;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 입력 값의 범위 (006 FR-001, FR-008, FR-009, FR-012, data-model 1장) */
class ProgramInputTest extends ProgramApiTestBase {

    @Test
    void 글의_길이() throws Exception {
        App host = host();

        accepts(host, "title", "가".repeat(60), " " + "가".repeat(60) + " ", "🏺".repeat(60));
        rejects(host, "title", null, "", "   ", "가".repeat(61));
        accepts(host, "intro", "", "가".repeat(3000));
        rejects(host, "intro", "가".repeat(3001));
        accepts(host, "detailAddress", "", "가".repeat(100));
        rejects(host, "detailAddress", "가".repeat(101));
        for (String field : List.of("inclusions", "materials")) {
            accepts(host, field, "", "가".repeat(1000));
            rejects(host, field, "가".repeat(1001));
        }
        rejects(host, "roadAddress", "가".repeat(201));
    }

    @Test
    void 숫자의_범위() throws Exception {
        App host = host();

        accepts(host, "price", 0, Integer.MAX_VALUE);
        rejects(host, "price", -1);
        accepts(host, "maxPartySize", 1, Integer.MAX_VALUE);
        rejects(host, "maxPartySize", 0);
        accepts(host, "bookingCloseHours", 0, 168);
        rejects(host, "bookingCloseHours", -1, 169);
        accepts(host, "durationMinutes", 1, 1440);
        rejects(host, "durationMinutes", 0, 1441);
    }

    @Test
    void 담을_수_없는_값은_읽지_못한_요청이다() throws Exception {
        App host = host();

        for (String field : List.of("price", "maxPartySize", "durationMinutes", "bookingCloseHours")) {
            expectError(create(host, with(titleOnly(), field, 2147483648L)), 400, "BAD_REQUEST");
        }
        for (String field : List.of("type", "level", "confirmMode")) {
            expectError(create(host, with(titleOnly(), field, "NONE")), 400, "BAD_REQUEST");
        }
        assertThat(count("program")).isZero();
    }

    @Test
    void 사진은_겹치지_않게_10장까지다() throws Exception {
        App host = host();
        List<Long> images = Stream.generate(this::newImage).limit(11).toList();

        accepts(host, "imageIds", images.subList(0, 10));
        rejects(host, "imageIds", images, List.of(images.get(0), images.get(0)));
        expectError(create(host, with(titleOnly(), "imageIds", Arrays.asList(images.get(0), null))), 400,
                "VALIDATION_FAILED");
    }

    @Test
    void 범위_밖의_값이_여럿이면_모두_알린다() throws Exception {
        App host = host();
        Map<String, Object> form = with(titleOnly(), "price", -1);
        form.put("title", "");
        form.put("durationMinutes", 0);

        expectInvalid(create(host, form), "title", "price", "durationMinutes");
    }

    private void accepts(App host, String field, Object... values) throws Exception {
        for (Object value : values) {
            expectCreated(create(host, with(titleOnly(), field, value)));
        }
    }

    private void rejects(App host, String field, Object... values) throws Exception {
        for (Object value : values == null ? new Object[] {null} : values) {
            expectInvalid(create(host, with(titleOnly(), field, value)), field);
        }
    }
}
