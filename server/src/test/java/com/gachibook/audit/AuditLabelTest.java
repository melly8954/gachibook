package com.gachibook.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.audit.access.AccessKind;
import com.gachibook.audit.access.AuditScreen;
import com.gachibook.audit.action.AuditAction;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 운영 기록의 값마다 화면의 이름이 하나씩 있는지 (012 screens 4장) */
class AuditLabelTest {

    private static final Path LABELS = Path.of("..", "packages", "shared", "src", "status", "labels.ts");

    @Test
    void 작업_종류와_화면과_접근_종류의_이름이_모두_있다() throws Exception {
        assertThat(keys("AUDIT_ACTION_LABELS"))
                .containsExactlyInAnyOrderElementsOf(Stream.of(AuditAction.values()).map(Enum::name).toList());
        assertThat(keys("AUDIT_SCREEN_LABELS"))
                .containsExactlyInAnyOrderElementsOf(Stream.of(AuditScreen.values()).map(AuditScreen::code).toList());
        assertThat(keys("ACCESS_KIND_LABELS"))
                .containsExactlyInAnyOrderElementsOf(Stream.of(AccessKind.values()).map(Enum::name).toList());
    }

    private static List<String> keys(String name) throws Exception {
        Matcher found = Pattern.compile(name + " = \\{(.*?)\\n}", Pattern.DOTALL).matcher(Files.readString(LABELS));
        assertThat(found.find()).as(name).isTrue();
        return Pattern.compile("'?([\\w-]+)'?: '[^']+'").matcher(found.group(1)).results()
                .map((MatchResult label) -> label.group(1)).toList();
    }
}
