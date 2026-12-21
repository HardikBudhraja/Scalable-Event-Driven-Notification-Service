package com.notification.processor.config;

import java.time.Clock;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Bean;

import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Configuration 
public class BeanConfiguration {

    @Bean
    public ObjectMapper objectMapper(){
        return JsonMapper.builder()
                .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
                .build();
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}
