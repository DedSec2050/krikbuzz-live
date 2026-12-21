package com.krikbuzz.krikbuzz_live.identity.bootstrap;


import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrapService implements ApplicationRunner {

    private final AdminProvisioningService provisioningService;

    @Value("${app.bootstrap-admin.email}")
    private String adminEmail;

    @Value("${app.bootstrap-admin.password}")
    private String adminPassword;

    public AdminBootstrapService(
            AdminProvisioningService provisioningService
    ) {
        this.provisioningService = provisioningService;
    }

    @Override
    public void run(ApplicationArguments args) {

        if (adminPassword == null || adminPassword.isBlank()
                || adminPassword.length() < 12) {
            throw new IllegalStateException(
                "A strong ADMIN_PASSWORD of at least 12 characters is required"
            );
        }

        provisioningService.provision(adminEmail, adminPassword);
    }
}