package com.krikbuzz.krikbuzz_live.identity.bootstrap;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.krikbuzz.krikbuzz_live.identity.entity.Role;
import com.krikbuzz.krikbuzz_live.identity.entity.User;
import com.krikbuzz.krikbuzz_live.identity.repository.UserRepository;

import java.util.UUID;

@Service
public class AdminProvisioningService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public AdminProvisioningService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void provision(String email, String password) {

        if (userRepository.existsByEmail(email)) {
            return;
        }

        User admin = new User(
            UUID.randomUUID(),
            "Krikbuzz Administrator",
            email,
            passwordEncoder.encode(password),
            Role.ADMIN
        );

        userRepository.save(admin);
    }
}