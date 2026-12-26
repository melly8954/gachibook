package com.gachibook.common.login;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

// 001 research R16
class LocalFixedCodeTest {

    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod", "local,prod", "local,dev", ""})
    void 개발_PC가_아닌데_값이_있으면_서버가_뜨지_않는다(String profiles) {
        contexts(profiles, "000000").run(context -> assertThat(context).hasFailed());
    }

    @Test
    void 개발_PC에서는_정한_값을_쓴다() {
        contexts("local", "000000").run(context -> {
            LocalFixedCode fixed = context.getBean(LocalFixedCode.class);
            assertThat(fixed.orElse(() -> "123456")).isEqualTo("000000");
            assertThat(fixed.matches("000000")).isTrue();
            assertThat(fixed.matches("123456")).isFalse();
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"local", "dev", "prod"})
    void 값이_없으면_어디서나_임의_값만_쓴다(String profile) {
        contexts(profile, "").run(context -> {
            LocalFixedCode fixed = context.getBean(LocalFixedCode.class);
            assertThat(fixed.orElse(() -> "123456")).isEqualTo("123456");
            assertThat(fixed.matches("")).isFalse();
            assertThat(fixed.matches("000000")).isFalse();
        });
    }

    @ParameterizedTest
    @CsvSource({"local,000000", "dev,123456", "prod,123456"})
    void 설정_파일에는_개발_PC에만_값이_있다(String profile, String expected) {
        new ApplicationContextRunner().withInitializer(new ConfigDataApplicationContextInitializer())
                .withUserConfiguration(LocalFixedCode.class).withPropertyValues("spring.profiles.active=" + profile)
                .run(context -> assertThat(context.getBean(LocalFixedCode.class).orElse(() -> "123456"))
                        .isEqualTo(expected));
    }

    private static ApplicationContextRunner contexts(String profiles, String code) {
        return new ApplicationContextRunner().withUserConfiguration(LocalFixedCode.class)
                .withPropertyValues("spring.profiles.active=" + profiles, "gachibook.login.fixed-code=" + code);
    }
}
