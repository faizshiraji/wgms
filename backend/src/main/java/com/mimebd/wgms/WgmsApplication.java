package com.mimebd.wgms;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class WgmsApplication {
    public static void main(String[] args) {
        SpringApplication.run(WgmsApplication.class, args);
    }
}
