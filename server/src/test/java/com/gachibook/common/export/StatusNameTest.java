package com.gachibook.common.export;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.booking.core.BookingStatus;
import com.gachibook.category.CategoryIcon;
import com.gachibook.common.security.Role;
import com.gachibook.home.banner.BannerLinkType;
import com.gachibook.host.profile.HostStatus;
import com.gachibook.host.review.ReviewStatus;
import com.gachibook.member.admin.AdminMemberStatus;
import com.gachibook.notice.NoticeAudience;
import com.gachibook.notice.NoticeDisplayStatus;
import com.gachibook.program.ProgramDisplayStatus;
import com.gachibook.terms.TermsType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** 파일과 운영 기록에 적는 이름이 화면의 이름과 같은지 (011 research R7, 012 research R6) */
class StatusNameTest {

    private static final Path SHARED = Path.of("..", "packages", "shared", "src");
    private static final Path LABELS = SHARED.resolve(Path.of("status", "labels.ts"));
    private static final Path WEB = Path.of("..", "web", "src");

    @Test
    void 상태는_화면과_같은_이름이다() throws Exception {
        assertThat(names(StatusName::ofMember, AdminMemberStatus.values())).isEqualTo(statuses("member"));
        assertThat(names(StatusName::ofBooking, BookingStatus.values())).isEqualTo(statuses("booking"));
        assertThat(names(StatusName::ofReview, ReviewStatus.values())).isEqualTo(statuses("hostReview"));
        assertThat(names(StatusName::ofHost, HostStatus.values())).isEqualTo(statuses("host"));
        assertThat(names(StatusName::ofProgram, ProgramDisplayStatus.values())).isEqualTo(statuses("program"));
        assertThat(names(StatusName::ofNotice, NoticeDisplayStatus.values())).isEqualTo(statuses("notice"));
        assertThat(Map.of("ACTIVE", StatusName.ofOperator(true), "INACTIVE", StatusName.ofOperator(false)))
                .isEqualTo(statuses("operator"));
    }

    @Test
    void 고르는_값은_화면과_같은_이름이다() throws Exception {
        assertThat(names(ValueName::ofAudience, NoticeAudience.values()))
                .isEqualTo(labels(LABELS, "NOTICE_AUDIENCE_LABELS = \\{(.*?)}", "(\\w+): '([^']*)'"));
        assertThat(names(ValueName::ofBannerLink, BannerLinkType.values()))
                .isEqualTo(labels(LABELS, "BANNER_LINK_LABELS = \\{(.*?)}", "(\\w+): '([^']*)'"));
        assertThat(names(ValueName::ofTerms, TermsType.values()))
                .isEqualTo(labels(SHARED.resolve(Path.of("terms", "terms.ts")), "TERMS_KINDS = \\[(.*?)]",
                        "type: '(\\w+)'.*?label: '([^']*)'"));
        assertThat(names(ValueName::ofRole, Role.SUPER_ADMIN, Role.OPERATIONS, Role.CONTENT))
                .isEqualTo(labels(WEB.resolve(Path.of("lib", "admin", "roles.ts")), "OPERATOR_ROLES = \\[(.*?)]",
                        "value: '(\\w+)', label: '([^']*)'"));
        assertThat(names(ValueName::ofIcon, CategoryIcon.values()))
                .isEqualTo(labels(WEB.resolve(Path.of("components", "category", "CategoryIcon.tsx")),
                        "const ICONS.*?= \\{(.*?)\\n}", "(\\w+): \\{ Icon: \\w+, label: '([^']*)'"));
    }

    @SafeVarargs
    private static <E extends Enum<E>> Map<String, String> names(Function<E, String> name, E... values) {
        return Stream.of(values).collect(Collectors.toMap(Enum::name, name));
    }

    private static Map<String, String> statuses(String group) throws Exception {
        return labels(LABELS, "^  " + group + ": \\{(.*?)}", "(\\w+): '([^']*)'");
    }

    private static Map<String, String> labels(Path file, String group, String item) throws Exception {
        Matcher found = Pattern.compile(group, Pattern.MULTILINE | Pattern.DOTALL).matcher(Files.readString(file));
        assertThat(found.find()).as(group).isTrue();
        Map<String, String> labels = new LinkedHashMap<>();
        Matcher label = Pattern.compile(item).matcher(found.group(1));
        while (label.find()) {
            labels.put(label.group(1), label.group(2));
        }
        return labels;
    }
}
