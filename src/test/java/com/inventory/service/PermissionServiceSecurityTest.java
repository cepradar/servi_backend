package com.inventory.service;

import com.inventory.repository.RolePermissionRepository;
import com.inventory.repository.RolesRepository;
import com.inventory.model.Rol;
import com.inventory.model.Permisos;
import com.inventory.dto.RolePermissionBulkDto;
import com.inventory.repository.PermisosRepository;
import com.inventory.repository.PermissionAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;

class PermissionServiceSecurityTest {

    @Test
    void createsMissingEcommercePermissionWhenSavingRoleAssignments() {
        RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
        RolesRepository roles = mock(RolesRepository.class);
        PermisosRepository permissions = mock(PermisosRepository.class);
        PermissionAuditLogRepository auditLog = mock(PermissionAuditLogRepository.class);
        Rol clientRole = new Rol("CLIENTE");
        RolePermissionBulkDto assignment = new RolePermissionBulkDto();
        assignment.setPermissionCode("ecommerce.read");
        assignment.setActive(true);

        when(roles.findByName("CLIENTE")).thenReturn(clientRole);
        when(permissions.findByCode("ecommerce.read")).thenReturn(java.util.Optional.empty());
        when(permissions.save(any(Permisos.class))).thenAnswer(invocation -> {
            Permisos permission = invocation.getArgument(0);
            ReflectionTestUtils.setField(permission, "id", 1L);
            return permission;
        });
        when(rolePermissions.findByRoleNameAndPermissionCode("CLIENTE", "ecommerce.read"))
                .thenReturn(java.util.Optional.empty());

        PermissionService service = new PermissionService();
        ReflectionTestUtils.setField(service, "rolePermissionRepository", rolePermissions);
        ReflectionTestUtils.setField(service, "rolesRepository", roles);
        ReflectionTestUtils.setField(service, "permisosRepository", permissions);
        ReflectionTestUtils.setField(service, "auditLogRepository", auditLog);

        service.updateRolePermissions("CLIENTE", List.of(assignment), "admin");

        verify(permissions).save(any(Permisos.class));
        verify(rolePermissions).save(any());
    }

    @Test
    void doesNotCreateUnknownPermissionsWhenSavingRoleAssignments() {
        RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
        RolesRepository roles = mock(RolesRepository.class);
        PermisosRepository permissions = mock(PermisosRepository.class);
        Rol adminRole = new Rol("ADMIN");
        RolePermissionBulkDto assignment = new RolePermissionBulkDto();
        assignment.setPermissionCode("unknown.permission");
        assignment.setActive(true);

        when(roles.findByName("ADMIN")).thenReturn(adminRole);
        when(permissions.findByCode("unknown.permission")).thenReturn(java.util.Optional.empty());

        PermissionService service = new PermissionService();
        ReflectionTestUtils.setField(service, "rolePermissionRepository", rolePermissions);
        ReflectionTestUtils.setField(service, "rolesRepository", roles);
        ReflectionTestUtils.setField(service, "permisosRepository", permissions);

        org.junit.jupiter.api.Assertions.assertThrows(
                IllegalArgumentException.class,
                () -> service.updateRolePermissions("ADMIN", List.of(assignment), "admin"));

        verifyNoInteractions(rolePermissions);
    }

    @Test
    void clientRoleNeverReceivesOrderOrSalesAuthorities() {
        RolePermissionRepository rolePermissions = mock(RolePermissionRepository.class);
        when(rolePermissions.findActivePermissionCodesByRoleName("CLIENTE"))
                .thenReturn(List.of(
                        "orders.read", "orders.create", "sales.read", "sales.create",
                        "inventory.read", "clients.read", "users.read", "audit.read",
                        "ecommerce.read"));
        RolesRepository roles = mock(RolesRepository.class);
        when(roles.findByName("CLIENTE")).thenReturn(new Rol("CLIENTE"));

        PermissionService service = new PermissionService();
        ReflectionTestUtils.setField(service, "rolePermissionRepository", rolePermissions);
        ReflectionTestUtils.setField(service, "rolesRepository", roles);

        Set<String> authorities = service.getAuthoritiesForRole("CLIENTE").stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        assertTrue(authorities.contains("ROLE_CLIENTE"));
        assertFalse(authorities.contains("orders.read"));
        assertFalse(authorities.contains("orders.create"));
        assertFalse(authorities.contains("sales.read"));
        assertFalse(authorities.contains("sales.create"));
        assertFalse(authorities.contains("inventory.read"));
        assertFalse(authorities.contains("clients.read"));
        assertFalse(authorities.contains("users.read"));
        assertFalse(authorities.contains("audit.read"));
        assertTrue(authorities.contains("ecommerce.read"));

        assertTrue(service.getActivePermissionCodes("CLIENTE").contains("ecommerce.read"));
        assertFalse(service.getActivePermissionCodes("CLIENTE").contains("inventory.read"));
    }
}
