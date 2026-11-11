package com.example.farmersApp.config;

import com.example.farmersApp.enums.Roles;
import com.example.farmersApp.master.models.UserCredentials;
import com.example.farmersApp.master.repositories.UserCredentialsRepository;
import com.example.farmersApp.utils.PasswordUtil;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminCredentialSeeder implements ApplicationRunner {

    @Autowired
    private UserCredentialsRepository userCredentialsRepository;

    @Value("${admin.default.userid:admin}")
    private String adminUserId;

    @Value("${admin.default.password:admin123}")
    private String adminPassword;

    @Override
    @Transactional(transactionManager = "masterTransactionManager")
    public void run(ApplicationArguments args) {
        if (!userCredentialsRepository.existsById(adminUserId)) {
            userCredentialsRepository.save(UserCredentials.builder()
                    .userId(adminUserId)
                    .password(PasswordUtil.hash(adminPassword))
                    .role(Roles.ADMIN)
                    .isActive(true)
                    .build());
            System.out.println("Seeded default admin credentials for userId=" + adminUserId);
        }
    }
}
