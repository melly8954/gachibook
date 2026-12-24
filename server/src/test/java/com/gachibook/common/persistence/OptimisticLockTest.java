package com.gachibook.common.persistence;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.probe.ProbeItem;
import com.gachibook.support.probe.ProbeItemRepository;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;

class OptimisticLockTest extends ApiTestBase {

    @Autowired
    ProbeItemRepository items;

    private ProbeItem item;

    @BeforeEach
    void data() {
        members.putMember(5, HostStatus.NONE);
        items.deleteAll();
        item = items.save(new ProbeItem("처음"));
    }

    @Test
    void 같은_버전으로_두_번_수정하면_두_번째는_거절하고_첫_번째가_남는다() throws Exception {
        expectOk(edit("", item.getVersion(), "먼저"));
        expectError(edit("", item.getVersion(), "나중"), 409, "CONFLICT_MODIFIED");

        assertThat(current().getTitle()).isEqualTo("먼저");
    }

    @Test
    void 다시_불러온_버전으로는_수정된다() throws Exception {
        expectOk(edit("", item.getVersion(), "먼저"));
        expectOk(edit("", current().getVersion(), "나중"));

        assertThat(current().getTitle()).isEqualTo("나중");
    }

    // 버전 비교를 둘 다 통과한 뒤 저장이 겹친 경우. 커밋할 때와 직접 flush할 때 나오는 예외가 다르다
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void 저장하는_순간_겹쳐도_같은_응답이다(boolean flush) throws Exception {
        expectError(edit("/overlapped?flush=" + flush, item.getVersion(), "나중"), 409, "CONFLICT_MODIFIED");

        assertThat(current().getTitle()).isEqualTo("먼저");
    }

    private HttpResponse<String> edit(String suffix, long version, String title) throws Exception {
        return sendJson("PUT", "/api/probe/items/" + item.getId() + suffix, bearer(MEMBER, 5),
                "{\"version\":%d,\"title\":\"%s\"}".formatted(version, title));
    }

    private ProbeItem current() {
        return items.findById(item.getId()).orElseThrow();
    }
}
