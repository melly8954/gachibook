package com.gachibook.common.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.core.BookingStatus;
import com.gachibook.member.admin.AdminMemberStatus;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

/** 파일에 적는 상태 이름이 화면의 이름과 같은지 (011 research R7) */
class StatusNameTest {

    private static final Path LABELS = Path.of("..", "packages", "shared", "src", "status", "labels.ts");

    @Test
    void 화면과_같은_이름이다() throws Exception {
        assertThat(names(AdminMemberStatus.values())).isEqualTo(labels("member"));
        assertThat(names(BookingStatus.values())).isEqualTo(labels("booking"));
    }

    private static Map<String, String> names(AdminMemberStatus... statuses) {
        return Arrays.stream(statuses).collect(Collectors.toMap(Enum::name, StatusName::ofMember));
    }

    private static Map<String, String> names(BookingStatus... statuses) {
        return Arrays.stream(statuses).collect(Collectors.toMap(Enum::name, StatusName::ofBooking));
    }

    private static Map<String, String> labels(String group) throws Exception {
        Matcher found = Pattern.compile("^  " + group + ": \\{(.*?)}", Pattern.MULTILINE | Pattern.DOTALL)
                .matcher(Files.readString(LABELS));
        assertThat(found.find()).as(group).isTrue();
        Map<String, String> labels = new LinkedHashMap<>();
        Matcher label = Pattern.compile("(\\w+): '([^']*)'").matcher(found.group(1));
        while (label.find()) {
            labels.put(label.group(1), label.group(2));
        }
        return labels;
    }
}
