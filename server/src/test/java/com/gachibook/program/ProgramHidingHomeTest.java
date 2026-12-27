package com.gachibook.program;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.security.Role;
import com.gachibook.home.HomeTestBase;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** 운영자가 비공개한 프로그램의 배너와 추천 (011 FR-001, 010 research R7) */
class ProgramHidingHomeTest extends HomeTestBase {

    @Test
    void 비공개하면_홈에서_빠지고_호스트가_다시_공개해야_돌아온다() throws Exception {
        App host = host();
        Staff operations = staff(Role.OPERATIONS);
        long program = shown(host, "주말 도자기");
        long banner = newBanner("PROGRAM", program);
        recommended(program);
        expectHome(program, banner, true);

        expectNull(hide(operations, program, "사유"));
        expectHome(program, banner, false);

        expectNull(releaseHiding(operations, program));
        expectHome(program, banner, false);

        expectOk(publish(host, program));
        expectHome(program, banner, true);
    }

    private void expectHome(long program, long banner, boolean shown) throws Exception {
        JsonNode home = home();
        assertThat(ids(home.get("banners")).contains(banner)).as("배너").isEqualTo(shown);
        assertThat(ids(home.get("recommendedPrograms")).contains(program)).as("추천").isEqualTo(shown);
        assertThat(ids(home.get("upcomingPrograms")).contains(program)).as("곧 열리는 프로그램").isEqualTo(shown);
    }
}
