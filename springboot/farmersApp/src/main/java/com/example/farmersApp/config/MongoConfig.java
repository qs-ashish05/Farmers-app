package com.example.farmersApp.config;

import com.mongodb.MongoClientSettings;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.mongodb.config.AbstractMongoClientConfiguration;

import java.util.concurrent.TimeUnit;

@Configuration
public class MongoConfig extends AbstractMongoClientConfiguration {

    @Value("${spring.data.mongodb.uri}")
    private String mongoUri;

    @Value("${spring.data.mongodb.database}")
    private String databaseName;

    @Override
    protected String getDatabaseName() {
        return databaseName;
    }

    @Override
    public MongoClient mongoClient() {
        MongoClientSettings settings = MongoClientSettings.builder()
                .applyConnectionString(new com.mongodb.ConnectionString(mongoUri))
                .applyToConnectionPoolSettings(b ->
                    b.maxSize(10)
                     .minSize(5)
                     .maxWaitTime(30, TimeUnit.SECONDS)
                     .maxConnectionLifeTime(10, TimeUnit.MINUTES)
                     .maxConnectionIdleTime(5, TimeUnit.MINUTES)
                )
                .applyToSocketSettings(b ->
                    b.connectTimeout(10, TimeUnit.SECONDS)
                     .readTimeout(30, TimeUnit.SECONDS)
                )
                .applyToClusterSettings(b ->
                    b.serverSelectionTimeout(10, TimeUnit.SECONDS)
                )
                .build();

        return MongoClients.create(settings);
    }
}
