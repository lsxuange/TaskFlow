package com.taskflow;

import com.taskflow.mapper.DatabaseHealthMapper;
import java.util.TimeZone;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.context.annotation.Bean;

@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
public class TaskFlowApplication {

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Shanghai"));
        SpringApplication.run(TaskFlowApplication.class, args);
    }

    @Bean
    ApplicationRunner verifyDatabaseConnection(DatabaseHealthMapper databaseHealthMapper) {
        return args -> databaseHealthMapper.ping();
    }
}
