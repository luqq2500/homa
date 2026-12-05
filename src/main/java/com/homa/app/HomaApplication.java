package com.homa.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * The composition root: the one place that knows every context, and wires each context's infra to its ports.
 * Everything is declared explicitly in a {@code @Configuration} here, so what runs can be read in one place.
 */
@SpringBootApplication
@EnableScheduling
public class HomaApplication {

    public static void main(String[] args) {
        SpringApplication.run(HomaApplication.class, args);
    }
}
