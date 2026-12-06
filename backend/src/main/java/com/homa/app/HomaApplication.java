package com.homa.app;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** The composition root: the only place that knows every context and wires infra to the ports. */
@SpringBootApplication(scanBasePackages = "com.homa")
public class HomaApplication {

    public static void main(String[] args) {
        SpringApplication.run(HomaApplication.class, args);
    }
}
