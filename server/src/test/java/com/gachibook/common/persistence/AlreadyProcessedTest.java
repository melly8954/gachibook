package com.gachibook.common.persistence;

import static com.gachibook.common.security.PrincipalType.MEMBER;
import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.ApiTestBase;
import com.gachibook.support.FakeAccountStatusReader.HostStatus;
import com.gachibook.support.probe.ProbeItem;
import com.gachibook.support.probe.ProbeItemRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

class AlreadyProcessedTest extends ApiTestBase {

    @Autowired
    ProbeItemRepository items;

    @Test
    void 같은_처리를_두_번_보내면_두_번째는_거절하고_현재_상태를_준다() throws Exception {
        members.putMember(5, HostStatus.NONE);
        String path = "/api/probe/items/" + items.save(new ProbeItem("신청")).getId() + "/approve";

        expectOk(send("POST", path, bearer(MEMBER, 5)));
        JsonNode error = expectError(send("POST", path, bearer(MEMBER, 5)), 409, "ALREADY_PROCESSED");

        assertThat(error.at("/details/currentStatus").asString()).isEqualTo("APPROVED");
        assertThat(error.get("fieldErrors").isNull()).isTrue();
    }
}
