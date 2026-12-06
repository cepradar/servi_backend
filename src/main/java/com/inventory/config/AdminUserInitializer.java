package com.inventory.config;

import com.inventory.model.Rol;
import com.inventory.model.User;
import com.inventory.repository.RolesRepository;
import com.inventory.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.util.UUID;

@Component
@Order(20)
public class AdminUserInitializer implements CommandLineRunner {

    private static final String ADMIN_USERNAME = "ADMIN";
    private static final String TECNICO_USERNAME = "TECNICO";
    private static final Logger logger = LoggerFactory.getLogger(AdminUserInitializer.class);

    @Autowired private UserRepository userRepository;
    @Autowired private RolesRepository rolesRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.bootstrap.admin-password:}")
    private String adminPassword;

    @Value("${app.bootstrap.technician-password:}")
    private String technicianPassword;

    @Override
    public void run(String... args) {
        Rol adminRole = ensureRole("ADMIN", "#4f46e5", "Administrador del sistema");
        Rol tecnicoRole = ensureRole("TECNICO", "#16a34a", "Tecnico de servicio");

        if (adminPassword != null && !adminPassword.isBlank()) {
            createUserIfMissing(ADMIN_USERNAME, adminPassword, adminRole, "Admin", "Inicial", "admin@local");
        } else if (!userRepository.existsById(ADMIN_USERNAME)) {
            logger.warn("No se creó el usuario ADMIN; configure APP_BOOTSTRAP_ADMIN_PASSWORD para inicializarlo de forma segura.");
        }

        if (technicianPassword != null && !technicianPassword.isBlank()) {
            createUserIfMissing(TECNICO_USERNAME, technicianPassword, tecnicoRole, "Tecnico", "Inicial", "tecnico@local");
        }

        Rol clientRole = ensureRole("CLIENTE", "#2563eb", "Cliente con acceso basico");
        createOnlineAttributionUserIfMissing(clientRole);
    }

    private void createOnlineAttributionUserIfMissing(Rol clientRole) {
        User onlineUser = userRepository.findById("ONLINE").orElse(null);
        if (onlineUser == null) {
            onlineUser = new User();
            onlineUser.setUsername("ONLINE");
            onlineUser.setPassword(passwordEncoder.encode(UUID.randomUUID().toString() + UUID.randomUUID()));
            onlineUser.setRole(clientRole);
            onlineUser.setFirstName("ONLINE");
            onlineUser.setLastName("ONLINE");
            onlineUser.setActivo(false);
            userRepository.save(onlineUser);
            return;
        }

        if (onlineUser.isActivo() || onlineUser.getRole() == null
                || !"CLIENTE".equalsIgnoreCase(onlineUser.getRole().getName())) {
            throw new IllegalStateException(
                    "El usuario reservado ONLINE debe ser una cuenta CLIENTE inactiva para atribución de ventas.");
        }
    }

    private Rol ensureRole(String roleName, String color, String description) {
        Rol role = rolesRepository.findByName(roleName);
        if (role == null) {
            role = rolesRepository.save(new Rol(roleName, color, description));
        }
        return role;
    }

    private void createUserIfMissing(String username, String rawPassword, Rol role,
                                     String firstName, String lastName, String email) {
        if (userRepository.existsById(username)) {
            return;
        }

        User user = new User();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setFirstName(firstName);
        user.setLastName(lastName);
        user.setEmail(email);

        userRepository.save(user);
    }
}
