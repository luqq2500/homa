package com.homa.app;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

class CorsTest {

    private static final String APP = "https://app.homa.test";
    private static final String OTHER = "https://other.example.test";

    @Nested
    @SpringBootTest(properties = "homa.cors.allowed-origins=" + APP)
    @AutoConfigureMockMvc
    @ActiveProfiles("contract")
    class WhenAnEnvironmentNamesItsWebBuilds {

        @Autowired
        MockMvc mvc;

        @Test
        void aNamedWebBuildMayCallTheApi() throws Exception {
            mvc.perform(get("/health").header("Origin", APP))
                    .andExpect(status().isOk())
                    .andExpect(header().string("Access-Control-Allow-Origin", APP));
        }

        @Test
        void anyOtherOriginIsRefused() throws Exception {
            mvc.perform(get("/health").header("Origin", OTHER)).andExpect(status().isForbidden());
        }
    }

    @Nested
    @SpringBootTest
    @AutoConfigureMockMvc
    @ActiveProfiles("contract")
    class WhenNoOriginIsNamed {

        @Autowired
        MockMvc mvc;

        @Test
        void noBrowserOriginIsAllowedToReadTheApi() throws Exception {
            mvc.perform(get("/health").header("Origin", APP))
                    .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        }
    }
}
