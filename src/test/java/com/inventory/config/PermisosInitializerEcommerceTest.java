package com.inventory.config;

import com.inventory.model.Permisos;
import com.inventory.model.Rol;
import com.inventory.model.RolePermission;
import com.inventory.repository.PermisosRepository;
import com.inventory.repository.RolePermissionRepository;
import com.inventory.repository.RolesRepository;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PermisosInitializerEcommerceTest {

    @Test
        void seedsEcommerceAndConfigurationPermissionsWithRoleDefaults() throws Exception {
        PermisosRepository permissions = mock(PermisosRepository.class);
        RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
        RolesRepository rolesRepository = mock(RolesRepository.class);
        Map<String, Permisos> catalog = new HashMap<>();
        Map<String, Rol> roles = Map.of(
                "ADMIN", new Rol("ADMIN"),
                "TECNICO", new Rol("TECNICO"),
                "CLIENTE", new Rol("CLIENTE"));
        List<RolePermission> assignments = new ArrayList<>();

        when(permissions.findByCode(anyString()))
                .thenAnswer(invocation -> Optional.ofNullable(catalog.get(invocation.getArgument(0))));
        when(permissions.save(any(Permisos.class))).thenAnswer(invocation -> {
            Permisos permission = invocation.getArgument(0);
            catalog.put(permission.getCode(), permission);
            return permission;
        });
        when(rolesRepository.findByName(anyString()))
                .thenAnswer(invocation -> roles.get(invocation.getArgument(0)));
        when(rolesRepository.save(any(Rol.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(rolePermissions.findByRoleNameAndPermissionCode(anyString(), anyString()))
                .thenReturn(Optional.empty());
        when(rolePermissions.save(any(RolePermission.class))).thenAnswer(invocation -> {
            RolePermission assignment = invocation.getArgument(0);
            assignments.add(assignment);
            return assignment;
        });

        PermisosInitializer initializer = new PermisosInitializer();
        ReflectionTestUtils.setField(initializer, "permisosRepo", permissions);
        ReflectionTestUtils.setField(initializer, "rolePermissionRepo", rolePermissions);
        ReflectionTestUtils.setField(initializer, "rolesRepo", rolesRepository);
        initializer.run();

        RolePermission clientEcommerce = assignments.stream()
                .filter(assignment -> "CLIENTE".equals(assignment.getRole().getName()))
                .filter(assignment -> "ecommerce.read".equals(assignment.getPermission().getCode()))
                .findFirst()
                .orElse(null);

        assertNotNull(clientEcommerce);
        assertTrue(clientEcommerce.isActive());

                assertConfigPermissionIsEnabledForAdmin(catalog, assignments, "config.sedes.read", "sedes");
                assertConfigPermissionIsEnabledForAdmin(catalog, assignments, "config.email.read", "email");
        }

        private void assertConfigPermissionIsEnabledForAdmin(Map<String, Permisos> catalog,
                        List<RolePermission> assignments, String code, String category) {
                Permisos permission = catalog.get(code);
                assertNotNull(permission);
                assertEquals("config", permission.getModuleKey());
                assertEquals(category, permission.getCategoryKey());

                RolePermission assignment = assignments.stream()
                                .filter(item -> "ADMIN".equals(item.getRole().getName()))
                                .filter(item -> code.equals(item.getPermission().getCode()))
                                .findFirst()
                                .orElse(null);
                assertNotNull(assignment);
                assertTrue(assignment.isActive());
    }
}
