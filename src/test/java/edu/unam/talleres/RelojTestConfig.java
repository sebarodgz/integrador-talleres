package edu.unam.talleres;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration
public class RelojTestConfig {

    @Bean
    @Primary
    public Clock relojDePrueba() {
        return Clock.fixed(
                Instant.parse("2026-12-01T12:00:00Z"),
                ZoneId.of("America/Argentina/Buenos_Aires"));
    }
}