package com.gachibook.common.address;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.common.address.AddressSearch.Found;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Import;

class SampleAddressSearchTest {

    private final AddressSearch search = new SampleAddressSearch();

    @Test
    void 도로명과_지번의_일부로_찾는다() {
        assertThat(search.search(" 분당구  불정로 ", 1).items()).extracting(AddressResult::roadAddress)
                .containsExactly("경기도 성남시 분당구 불정로 6");
        assertThat(search.search("정자동", 1).items()).hasSize(1);
        assertThat(search.search("없는 주소", 1)).isEqualTo(new Found(java.util.List.of(), 0));
    }

    @Test
    void 다음_쪽은_비어_있고_전체_수는_그대로다() {
        Found second = search.search("서울특별시", 2);

        assertThat(second.items()).isEmpty();
        assertThat(second.totalElements()).isEqualTo(3);
    }

    @Test
    void 도로명주소가_똑같아야_하나로_찾는다() {
        assertThat(search.find("경기도 성남시 분당구 불정로 6")).hasValueSatisfying(address -> {
            assertThat(address.zipCode()).isEqualTo("13561");
            assertThat(address.regionCode()).isEqualTo("41135");
            assertThat(address.sido()).isEqualTo("경기도");
            assertThat(address.sigungu()).isEqualTo("성남시 분당구");
        });
        assertThat(search.find("세종특별자치시 한누리대로 2130"))
                .hasValueSatisfying(address -> assertThat(address.sigungu()).isNull());
        assertThat(search.find("경기도 성남시 분당구 불정로")).isEmpty();
    }

    @Test
    void 찾는_방법을_정하지_않으면_서버가_뜨지_않는다() {
        ApplicationContextRunner contexts = new ApplicationContextRunner().withUserConfiguration(AddressUser.class);

        contexts.run(context -> assertThat(context).hasFailed());
        contexts.withPropertyValues("gachibook.address.type=sample")
                .run(context -> assertThat(context).hasSingleBean(SampleAddressSearch.class));
    }

    /** 주소 검색을 쓰는 서비스를 대신하는 빈 */
    @Import(SampleAddressSearch.class)
    static class AddressUser {

        AddressUser(AddressSearch search) {
            assertThat(search).isNotNull();
        }
    }
}
