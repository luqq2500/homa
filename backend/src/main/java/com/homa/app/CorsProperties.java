package com.homa.app;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Origins of the web builds that may call the API from a browser. None unless an environment names them. */
@ConfigurationProperties("homa.cors")
record CorsProperties(List<String> allowedOrigins) {

    CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : List.copyOf(allowedOrigins);
    }
}
