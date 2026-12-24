package com.gachibook.common.paging;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.probe.ProbeItem;
import com.gachibook.support.probe.ProbeItemRepository;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class PagingResponseTest extends ApiTestBase {

    private static final String LIST = "/api/probe/items";

    @Autowired
    ProbeItemRepository items;

    @BeforeEach
    void twelveItems() {
        members.putMember(5, HostStatus.NONE);
        items.deleteAll();
        IntStream.rangeClosed(1, 12).forEach(i -> items.save(new ProbeItem("항목%02d".formatted(i))));
    }

    @Test
    void 관리_목록은_1부터_세는_페이지와_전체_수를_준다() throws Exception {
        JsonNode first = list(LIST + "?page=1&sort=createdAt,desc");

        assertThat(first.propertyNames())
                .containsExactlyInAnyOrder("items", "page", "size", "totalElements", "totalPages");
        assertThat(first.get("items").size()).isEqualTo(10);
        assertThat(first.get("page").asInt()).isEqualTo(1);
        assertThat(first.get("size").asInt()).isEqualTo(10);
        assertThat(first.get("totalElements").asLong()).isEqualTo(12);
        assertThat(first.get("totalPages").asInt()).isEqualTo(2);
    }

    @Test
    void 관리_목록은_요청한_정렬과_페이지를_따른다() throws Exception {
        JsonNode second = list(LIST + "?page=2&sort=title,desc");

        assertThat(second.get("page").asInt()).isEqualTo(2);
        assertThat(second.at("/items/0").asString()).isEqualTo("항목02");
        assertThat(second.at("/items/1").asString()).isEqualTo("항목01");
    }

    @Test
    void 손님_목록은_첫_응답에만_전체_수를_준다() throws Exception {
        JsonNode first = list(LIST + "/guest");
        assertThat(first.propertyNames()).containsExactlyInAnyOrder("items", "nextCursor", "totalElements");
        assertThat(first.get("items").size()).isEqualTo(10);
        assertThat(first.get("totalElements").asLong()).isEqualTo(12);

        JsonNode next = list(LIST + "/guest?cursor=" + first.get("nextCursor").asString());
        // 필드를 빼지 않고 null로 준다 (001 research R9)
        assertThat(next.propertyNames()).containsExactlyInAnyOrder("items", "nextCursor", "totalElements");
        assertThat(next.at("/items/0").asString()).isEqualTo("항목02");
        assertThat(next.get("items").size()).isEqualTo(2);
        assertThat(next.get("totalElements").isNull()).isTrue();
        assertThat(next.get("nextCursor").isNull()).isTrue();
    }

    @Test
    void 삭제하면_내용_없이_200이다() throws Exception {
        long id = items.findAll().getFirst().getId();

        assertThat(expectOk(send("DELETE", LIST + "/" + id, bearer(MEMBER, 5))).isNull()).isTrue();
        assertThat(items.existsById(id)).isFalse();
    }

    private JsonNode list(String path) throws Exception {
        return expectOk(get(path, bearer(MEMBER, 5)));
    }
}
