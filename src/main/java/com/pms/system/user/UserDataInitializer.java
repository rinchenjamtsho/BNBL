package com.pms.system.user;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.pms.system.employee.repository.EmployeeRepository;
import com.pms.system.pms.entity.Employee;
import com.pms.system.user.entity.User;
import com.pms.system.user.repository.RoleRepository;
import com.pms.system.user.repository.UserRepository;
import com.pms.system.util.DateUtil;
import com.pms.system.enums.ApplicationStatus;

@Component
public class UserDataInitializer implements CommandLineRunner {

    private static final Logger logger = LoggerFactory.getLogger(UserDataInitializer.class);

    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final RoleRepository roleRepository;

    public UserDataInitializer(UserRepository userRepository, EmployeeRepository employeeRepository,
            RoleRepository roleRepository) {
        this.userRepository = userRepository;
        this.employeeRepository = employeeRepository;
        this.roleRepository = roleRepository;
    }

    @Override
    @Transactional
    public void run(String... args) throws Exception {
        // Find the existing reference user ttobgay to reuse its encoded password
        Optional<User> ref = userRepository.findByUsername("ttobgay");
        if (ref.isEmpty()) {
            logger.warn("Reference user 'ttobgay' not found. Skipping creation of supervisor/employee users.");
            return;
        }

        User ttob = ref.get();
        String encodedPassword = ttob.getPassword();
        if (encodedPassword == null || encodedPassword.isBlank()) {
            logger.warn("Reference user 'ttobgay' has no encoded password. Skipping creation.");
            return;
        }

        // Pick one employee who has a manager (so we can create both employee and their supervisor user)
        Optional<Employee> maybeEmp = employeeRepository.findAll().stream()
                .filter(e -> e.getEmail() != null && !e.getEmail().isBlank() && e.getManager() != null)
                .findFirst();

        if (maybeEmp.isEmpty()) {
            logger.warn("No suitable employee found to create sample users. Ensure employees exist in DB.");
            return;
        }

        Employee employee = maybeEmp.get();
        Employee manager = employee.getManager();

        // Supervisor username: use manager.employeeCode (fallback to email local-part)
        String supUsername = safeUsername(manager.getEmployeeCode(), manager.getEmail());
        // Employee username: use employee.employeeCode
        String empUsername = safeUsername(employee.getEmployeeCode(), employee.getEmail());

        createIfMissing(supUsername, manager.getEmail(), manager.getEmployeeName(), encodedPassword, "APPROVER");
        createIfMissing(empUsername, employee.getEmail(), employee.getEmployeeName(), encodedPassword, "USER");
    }

    private String safeUsername(String code, String email) {
        if (code != null && !code.isBlank()) {
            return code.trim().toLowerCase();
        }
        if (email != null && email.contains("@")) {
            return email.substring(0, email.indexOf('@')).toLowerCase();
        }
        return "user_" + System.currentTimeMillis();
    }

    private void createIfMissing(String username, String email, String fullName, String encodedPassword, String roleName) {
        try {
            if (username == null || username.isBlank() || email == null || email.isBlank()) {
                logger.warn("Skipping creation for username/email invalid: {} / {}", username, email);
                return;
            }

            if (userRepository.existsByUsername(username)) {
                logger.info("User already exists: {}", username);
                return;
            }

            User u = new User();
            u.setUsername(username);
            u.setPassword(encodedPassword); // reuse encoded password from ttobgay
            u.setEmailAddress(email);
            u.setCreatedat(DateUtil.getCurrentDateTime());
            u.setStatus(ApplicationStatus.ACTIVE);

            // split full name into firstname/lastname
            if (fullName != null && !fullName.isBlank()) {
                String[] parts = fullName.trim().split("\\s+", 2);
                u.setFirstname(parts[0]);
                if (parts.length > 1) u.setLastname(parts[1]);
            }

            // attach role if available
            roleRepository.findByRoleName(roleName).ifPresent(role -> u.addRole(role));

            userRepository.save(u);

            logger.info("Created user '{}' with email {} and role {}", username, email, roleName);
        } catch (Exception e) {
            logger.error("Error creating user {}", username, e);
        }
    }
}
