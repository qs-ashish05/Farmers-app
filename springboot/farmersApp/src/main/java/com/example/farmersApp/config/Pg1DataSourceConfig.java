package com.example.farmersApp.config;

import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.boot.jpa.EntityManagerFactoryBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

import javax.sql.DataSource;
import java.util.HashMap;
import java.util.Map;

@Configuration
@EnableTransactionManagement
@EnableJpaRepositories(
        basePackages = "com.example.farmersApp.repositories",
        entityManagerFactoryRef = "pg1EntityManagerFactory",
        transactionManagerRef = "pg1TransactionManager"
)
public class Pg1DataSourceConfig {

    @Primary
    @Bean(name = "pg1DataSource")
    @ConfigurationProperties(prefix = "spring.datasource.pg1")
    public DataSource pg1DataSource() {
        return DataSourceBuilder.create().build();
    }

    @Primary
    @Bean(name = "pg1EntityManagerFactory")
    public LocalContainerEntityManagerFactoryBean pg1EntityManagerFactory(
            EntityManagerFactoryBuilder builder,
            @Qualifier("pg1DataSource") DataSource dataSource) {
        return builder
                .dataSource(dataSource)
                .packages("com.example.farmersApp.models")
                .persistenceUnit("pg1")
                .properties(jpaProperties())
                .build();
    }

    @Primary
    @Bean(name = "pg1TransactionManager")
    public PlatformTransactionManager pg1TransactionManager(
            @Qualifier("pg1EntityManagerFactory") EntityManagerFactory entityManagerFactory) {
        return new JpaTransactionManager(entityManagerFactory);
    }

    private Map<String, Object> jpaProperties() {
        Map<String, Object> props = new HashMap<>();
        props.put("hibernate.hbm2ddl.auto", "update");
        props.put("hibernate.dialect", "org.hibernate.dialect.PostgreSQLDialect");
        props.put("hibernate.show_sql", "true");
        props.put("hibernate.physical_naming_strategy",
                "org.hibernate.boot.model.naming.CamelCaseToUnderscoresNamingStrategy");
        return props;
    }
}
