package com.inventory.controller;

import com.inventory.dto.UserDto;
import com.inventory.dto.CreateUserRequest;
import com.inventory.dto.UsuarioSedeDto;
import com.inventory.model.User;
import com.inventory.model.Rol;
import com.inventory.service.UsuarioService;
import com.inventory.service.SedeService;
import com.inventory.repository.RolesRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@RestController
@RequestMapping("/api/users")
public class UserManagementController {

    private static final Logger logger = LoggerFactory.getLogger(UserManagementController.class);

    @Autowired
    private UsuarioService userService;

    @Autowired
    private RolesRepository roleRepository;

    @Autowired
    private SedeService sedeService;

    @PreAuthorize("hasAnyAuthority('users.read','config.user-types.read')")
    @GetMapping
    public ResponseEntity<List<UserDto>> getAllUsers() {
        try {
            List<UserDto> users = userService.obtenerUsuarios();
            return ResponseEntity.ok(users);
        } catch (Exception e) {
            logger.error("Error al obtener usuarios: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/roles/available")
    @PreAuthorize("hasAnyAuthority('users.read','config.user-types.read')")
    public ResponseEntity<List<Rol>> getAvailableRoles() {
        try {
            List<Rol> roles = roleRepository.findAll();
            return ResponseEntity.ok(roles);
        } catch (Exception e) {
            logger.error("Error al obtener roles: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/form-data")
    @PreAuthorize("hasAnyAuthority('users.read','config.user-types.read')")
    public ResponseEntity<java.util.Map<String, Object>> formData() {
        try {
            java.util.List<Rol> roles = roleRepository.findAll();
            java.util.List<com.inventory.dto.SedeDto> sedes = sedeService.listarSedesActivas();
            return ResponseEntity.ok(java.util.Map.of("roles", roles, "sedes", sedes));
        } catch (Exception e) {
            logger.error("Error al obtener form-data usuarios: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/technicians")
    @PreAuthorize("hasAnyAuthority('users.read','config.user-types.read')")
    public ResponseEntity<List<UserDto>> getTechnicians() {
        try {
            List<UserDto> technicians = userService.obtenerTecnicos();
            return ResponseEntity.ok(technicians);
        } catch (Exception e) {
            logger.error("Error al obtener técnicos: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
    @PreAuthorize("hasAnyAuthority('users.read','config.user-types.read')")
    @GetMapping("/{username}")
    public ResponseEntity<UserDto> getUserByUsername(@PathVariable String username) {
        try {
            Optional<UserDto> userDto = userService.findByUsername(username);
            if (userDto.isPresent()) {
                return ResponseEntity.ok(userDto.get());
            }
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            logger.error("Error al obtener usuario: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PreAuthorize("hasAuthority('users.create')")
    @PostMapping
    public ResponseEntity<UserDto> createUser(@RequestBody CreateUserRequest userDto) {
        try {
            // Buscar el rol en la base de datos
            Rol role = roleRepository.findByName(userDto.getRole());
            if (role == null) {
                logger.error("El rol especificado no existe: {}", userDto.getRole());
                return ResponseEntity.badRequest().body(null);
            }
            
            // Crear el DTO para registrar el usuario
            com.inventory.dto.UpdatePswUserDto updatePswUserDto = new com.inventory.dto.UpdatePswUserDto(
                userDto.getUsername(),
                userDto.getPassword(),
                role
            );
            
            User createdUser = userService.registerUser(updatePswUserDto);
            
            // Actualizar campos adicionales
            if (userDto.getEmail() != null) createdUser.setEmail(userDto.getEmail());
            if (userDto.getFirstName() != null) createdUser.setFirstName(userDto.getFirstName());
            if (userDto.getLastName() != null) createdUser.setLastName(userDto.getLastName());
            if (userDto.getTelefono() != null) createdUser.setTelefono(userDto.getTelefono());
            userService.saveUser(createdUser);
            
            logger.debug("Usuario creado exitosamente: {}", userDto.getUsername());
            return ResponseEntity.status(HttpStatus.CREATED).body(new UserDto(createdUser));
        } catch (Exception e) {
            logger.error("Error al crear usuario: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(null);
        }
    }

    @PreAuthorize("hasAuthority('users.update')")
    @PutMapping("/{username}")
    public ResponseEntity<UserDto> updateUser(@PathVariable String username, @RequestBody UserDto userDto) {
        try {
            User updatedUser = userService.updateUser(username, userDto);
            logger.debug("Usuario actualizado exitosamente: {}", username);
            return ResponseEntity.ok(new UserDto(updatedUser));
        } catch (IllegalArgumentException e) {
            logger.error("Usuario no encontrado: {}", username);
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            logger.error("Error al actualizar usuario: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PreAuthorize("hasAuthority('users.delete')")
    @DeleteMapping("/{username}")
    public ResponseEntity<Void> deleteUser(@PathVariable String username) {
        try {
            userService.deleteUser(username);
            logger.debug("Usuario eliminado exitosamente: {}", username);
            return ResponseEntity.noContent().build();
        } catch (IllegalArgumentException e) {
            logger.error("Usuario no encontrado: {}", username);
            return ResponseEntity.notFound().build();
        } catch (Exception e) {
            logger.error("Error al eliminar usuario: {}", e.getMessage());
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    // ── Gestión de sedes por usuario ─────────────────────────────────────────

    @PreAuthorize("hasAnyAuthority('users.read','config.sedes.read')")
    @GetMapping("/{username}/sedes")
    public ResponseEntity<?> getSedesUsuario(@PathVariable String username) {
        try {
            return ResponseEntity.ok(sedeService.listarSedesDeUsuario(username));
        } catch (Exception e) {
            logger.error("Error al obtener sedes del usuario {}: {}", username, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasAnyAuthority('users.update','config.sedes.update')")
    @PostMapping("/{username}/sedes/{codigoSede}")
    public ResponseEntity<?> asignarSedeAUsuario(@PathVariable String username,
                                                  @PathVariable String codigoSede) {
        try {
            UsuarioSedeDto asignacion = sedeService.asignarSedeAUsuario(username, codigoSede);
            return ResponseEntity.status(HttpStatus.CREATED).body(asignacion);
        } catch (IllegalStateException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(java.util.Map.of("error", e.getMessage()));
        } catch (Exception e) {
            logger.error("Error al asignar sede {} al usuario {}: {}", codigoSede, username, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(java.util.Map.of("error", e.getMessage()));
        }
    }

    @PreAuthorize("hasAnyAuthority('users.update','config.sedes.update')")
    @DeleteMapping("/{username}/sedes/{codigoSede}")
    public ResponseEntity<?> removerSedeDeUsuario(@PathVariable String username,
                                                   @PathVariable String codigoSede) {
        try {
            sedeService.removerSedeDeUsuario(username, codigoSede);
            return ResponseEntity.ok(java.util.Map.of("mensaje", "Sede removida del usuario exitosamente"));
        } catch (Exception e) {
            logger.error("Error al remover sede {} del usuario {}: {}", codigoSede, username, e.getMessage());
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(java.util.Map.of("error", e.getMessage()));
        }
    }
}
