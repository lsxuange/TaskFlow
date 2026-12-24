package com.taskflow.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class TaskClockConfig {
    @Bean
    Clock taskClock() { return Clock.system(ZoneId.of("Asia/Shanghai")); }
}
