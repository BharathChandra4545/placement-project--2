package com.bharathinternships.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
public class DeadlineConfiguration {

    @Bean
    Clock deadlineClock(@Value("${app.deadline-zone:Asia/Kolkata}") String deadlineZone) {
        return Clock.system(ZoneId.of(deadlineZone));
    }
}
