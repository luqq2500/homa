package com.homa.app;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The contract's header. It names no server: the same contract serves every environment. */
@Configuration
class OpenApiConfiguration {

    @Bean
    OpenAPI homaApi() {
        return new OpenAPI().info(new Info().title("Homa API").version("1"));
    }

    @Bean
    OpenApiCustomizer withoutTheRequestServer() {
        return openApi -> openApi.setServers(null);
    }
}
