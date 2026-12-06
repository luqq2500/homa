package com.homa.app;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells a deployment, and the web builds' first call, that the API is up. */
@RestController
@Tag(name = "Health")
class HealthController {

    @GetMapping(path = "/health", produces = MediaType.APPLICATION_JSON_VALUE)
    @Operation(operationId = "health", summary = "Is the API up")
    HealthResponse health() {
        return new HealthResponse("UP");
    }
}
