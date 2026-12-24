package com.taskflow.config;

import com.fasterxml.jackson.datatype.jsr310.deser.LocalDateTimeDeserializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class JacksonConfig {

    private static final DateTimeFormatter DATE_TIME_FORMAT = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss");

    @Bean
    Jackson2ObjectMapperBuilderCustomizer dateTimeFormat() {
        return builder -> builder
                .serializers(new LocalDateTimeSerializer(DATE_TIME_FORMAT))
                .deserializers(new LocalDateTimeDeserializer(DATE_TIME_FORMAT));
    }
}
