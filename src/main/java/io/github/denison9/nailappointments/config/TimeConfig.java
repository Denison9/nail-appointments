package io.github.denison9.nailappointments.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

// Το «τώρα» της εφαρμογής είναι η ώρα του μαγαζιού (Ελλάδα), όχι η ώρα του server.
// Ένας server σε Docker/cloud τρέχει συνήθως σε UTC: χωρίς αυτό, το LocalDateTime.now()
// θα ήταν 2 ώρες πίσω (3 το καλοκαίρι).
@Configuration
public class TimeConfig {

    @Bean
    public Clock clock() {
        return Clock.system(ZoneId.of("Europe/Athens"));
    }
}
