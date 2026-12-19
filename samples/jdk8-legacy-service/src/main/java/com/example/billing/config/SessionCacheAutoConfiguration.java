package com.example.billing.config;

import com.example.billing.cache.SessionCacheSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class SessionCacheAutoConfiguration {

    @Bean
    public SessionCacheSerializer sessionCacheSerializer() {
        return new SessionCacheSerializer();
    }
}
