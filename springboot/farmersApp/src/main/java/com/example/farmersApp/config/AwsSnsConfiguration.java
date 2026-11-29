package com.example.farmersApp.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sns.SnsClient;

@Configuration
@ConditionalOnProperty(prefix = "otp.sms", name = "enabled", havingValue = "true")
public class AwsSnsConfiguration {

    @Bean(destroyMethod = "close")
    public SnsClient snsClient(@Value("${aws.sns.region}") String region) {
        return SnsClient.builder()
                .region(Region.of(region))
                .build();
    }
}