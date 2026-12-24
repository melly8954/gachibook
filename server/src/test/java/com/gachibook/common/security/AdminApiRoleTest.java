package com.gachibook.common.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.gachibook.support.OperatorApiTestBase;
import java.lang.annotation.Annotation;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * 관리자 API에 역할 표시가 빠지지 않았는지 확인 (002 research R1)
 *
 * <p>표시가 없으면 모든 운영자에게 열린다. 등록된 API를 모두 보므로 다른 기능이 더한 API도 걸린다.
 */
class AdminApiRoleTest extends OperatorApiTestBase {

    private static final List<Class<? extends Annotation>> MARKS =
            List.of(AnyOperator.class, BackofficeOnly.class, CmsOnly.class, SuperAdminOnly.class);

    @Autowired
    RequestMappingHandlerMapping requestMappingHandlerMapping;

    @Test
    void 모든_관리자_API에_역할_표시가_하나씩_있다() {
        List<String> login = PublicApis.ALL.apis().stream().map(PublicApi::pattern).toList();
        List<HandlerMethod> admin = requestMappingHandlerMapping.getHandlerMethods().entrySet().stream()
                .filter(api -> api.getKey().getPatternValues().stream()
                        .anyMatch(path -> path.startsWith("/api/admin/") && !login.contains(path)))
                .map(java.util.Map.Entry::getValue).toList();

        assertThat(admin).extracting(HandlerMethod::getMethod).extracting(java.lang.reflect.Method::getName)
                .contains("uploadAdminImage", "getMyOperatorAccount");
        assertThat(admin).allSatisfy(method -> assertThat(marksOf(method)).as(method.toString()).hasSize(1));
    }

    private static List<Class<? extends Annotation>> marksOf(HandlerMethod method) {
        return MARKS.stream().filter(mark -> Stream.of(method.getMethod(), method.getBeanType())
                .anyMatch(place -> AnnotatedElementUtils.hasAnnotation(place, mark))).toList();
    }
}
