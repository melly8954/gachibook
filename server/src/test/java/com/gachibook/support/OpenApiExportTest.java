package com.gachibook.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.SerializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** API 명세를 packages/api-types/openapi.json으로 내보낸다. `pnpm gen:api`가 실행한다 (001 research R4) */
@Tag("openapi-export")
@AutoConfigureMockMvc
class OpenApiExportTest extends IntegrationTestBase {

    @Autowired
    MockMvc mvc;

    @Test
    @WithMockUser
    void 명세를_파일로_내보낸다() throws Exception {
        String spec = mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs"))
                .andReturn().getResponse().getContentAsString();
        // 실행할 때마다 같은 결과가 나오게 키 순서를 고정
        JsonMapper mapper = JsonMapper.builder()
                .enable(SerializationFeature.INDENT_OUTPUT)
                .enable(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS)
                .build();
        Object tree = mapper.readValue(spec, Object.class);
        JsonNode root = mapper.readTree(spec);
        assertThat(root.path("openapi").asString()).startsWith("3.1");
        Files.writeString(Path.of("../packages/api-types/openapi.json"),
                mapper.writeValueAsString(tree).replace("\r\n", "\n") + "\n");
    }
}
