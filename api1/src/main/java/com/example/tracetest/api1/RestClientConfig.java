package com.example.tracetest.api1;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class RestClientConfig {

    @Bean
    RestClient api2RestClient(
            RestClient.Builder builder,
            @Value("${api2.base-url:http://localhost:8082}") String api2BaseUrl
    ) {
        return builder
                .baseUrl(api2BaseUrl)
                .build();
    }
}
