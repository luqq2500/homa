package com.homa.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Plan §7, Contract: {@code docs/openapi.yaml} is exactly what the controllers describe. The web apps generate their
 * API types from that file, so it is never edited by hand. After changing a controller or a DTO, regenerate it with
 * {@code ./mvnw test -Dtest=OpenApiContractTest -Dopenapi.update=true} and commit it with the change.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("contract")
class OpenApiContractTest {

    private static final Path CONTRACT = Path.of("..", "docs", "openapi.yaml");

    @Autowired
    MockMvc mvc;

    @Test
    void openApiYamlMatchesTheControllers() throws Exception {
        String described = mvc.perform(get("/v3/api-docs.yaml"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        if (Boolean.getBoolean("openapi.update")) {
            Files.writeString(CONTRACT, normalise(described), StandardCharsets.UTF_8);
        }

        assertThat(normalise(read()))
                .as("docs/openapi.yaml is out of date. Regenerate it: ./mvnw test -Dtest=OpenApiContractTest -Dopenapi.update=true")
                .isEqualTo(normalise(described));
    }

    private static String read() throws IOException {
        return Files.exists(CONTRACT) ? Files.readString(CONTRACT, StandardCharsets.UTF_8) : "";
    }

    private static String normalise(String yaml) {
        return yaml.replace("\r\n", "\n").stripTrailing() + "\n";
    }
}
