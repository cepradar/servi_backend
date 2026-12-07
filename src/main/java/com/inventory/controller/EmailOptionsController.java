package com.inventory.controller;

import com.inventory.dto.EmailOptionsDto;
import com.inventory.repository.RolesRepository;
import com.inventory.repository.SedeRepository;
import com.inventory.repository.UserRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Comparator;

@RestController
@RequestMapping("/api/correo/opciones")
public class EmailOptionsController {

    private final UserRepository userRepository;
    private final RolesRepository rolesRepository;
    private final SedeRepository sedeRepository;

    public EmailOptionsController(UserRepository userRepository, RolesRepository rolesRepository,
                                  SedeRepository sedeRepository) {
        this.userRepository = userRepository;
        this.rolesRepository = rolesRepository;
        this.sedeRepository = sedeRepository;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('config.email.read')")
    public EmailOptionsDto listar() {
        var users = userRepository.findAll().stream()
                .filter(user -> user.isActivo() && user.getEmail() != null && !user.getEmail().isBlank())
                .map(user -> new EmailOptionsDto.UserOption(user.getUsername(), user.getEmail(),
                        user.getRole() == null ? "" : user.getRole().getName()))
                .sorted(Comparator.comparing(EmailOptionsDto.UserOption::username, String.CASE_INSENSITIVE_ORDER))
                .toList();
        var roles = rolesRepository.findAll().stream().map(role -> role.getName()).sorted().toList();
        var sedes = sedeRepository.findByActivoTrue().stream()
                .map(branch -> new EmailOptionsDto.BranchOption(branch.getCodigoSede(), branch.getNombre()))
                .sorted(Comparator.comparing(EmailOptionsDto.BranchOption::nombre, String.CASE_INSENSITIVE_ORDER))
                .toList();
        return new EmailOptionsDto(users, roles, sedes);
    }
}