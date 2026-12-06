package com.inventory.service;

import com.inventory.dto.PermissionCatalogDto;
import com.inventory.dto.PermissionDto;
import com.inventory.dto.RolePermissionBulkDto;
import com.inventory.model.PermissionAuditLog;
import com.inventory.model.Permisos;
import com.inventory.model.Rol;
import com.inventory.model.RolePermission;
import com.inventory.repository.PermissionAuditLogRepository;
import com.inventory.repository.PermisosRepository;
import com.inventory.repository.RolePermissionRepository;
import com.inventory.repository.RolesRepository;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

@Service("permissionService")
public class PermissionService {

    @Autowired
    private RolePermissionRepository rolePermissionRepository;

    @Autowired
    private PermisosRepository permisosRepository;

    @Autowired
    private RolesRepository rolesRepository;

    @Autowired
    private PermissionAuditLogRepository auditLogRepository;

        // Cache de permisos por rol para reducir consultas a la BD.
        // La clave es el nombre del rol; el valor guarda la lista de códigos y la versión.
        private final java.util.concurrent.ConcurrentHashMap<String, CachedPermissions> permissionsCache = new java.util.concurrent.ConcurrentHashMap<>();

        private static class CachedPermissions {
                final java.util.List<String> codes;
                final Long version;

                CachedPermissions(java.util.List<String> codes, Long version) {
                        this.codes = codes;
                        this.version = version;
                }
        }

    public boolean hasPermission(
            Authentication authentication,
            String permissionCode) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                permissionCode == null ||
                permissionCode.isBlank()) {
            return false;
        }

        return authentication
                .getAuthorities()
                .stream()
                .anyMatch(
                        authority -> permissionCode.equals(
                                authority.getAuthority()));
    }

    public boolean hasAnyPermission(
            Authentication authentication,
            String codesCommaSeparated) {

        if (authentication == null ||
                !authentication.isAuthenticated() ||
                codesCommaSeparated == null) {
            return false;
        }

        Set<String> userAuthorities = authentication
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        return Arrays.stream(
                codesCommaSeparated.split(","))
                .map(String::trim)
                .filter(code -> !code.isBlank())
                .anyMatch(userAuthorities::contains);
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Consulta de permisos efectivos
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Lista todos los permisos del catálogo indicando si están asignados al rol.
     */
    public List<PermissionDto> getPermissionsForRole(String roleName) {
        List<RolePermission> rolePerms = rolePermissionRepository.findByRoleName(roleName);
        Map<Long, RolePermission> byPermId = new HashMap<>();
        for (RolePermission rp : rolePerms) {
            byPermId.put(rp.getPermission().getId(), rp);
        }

        return permisosRepository.findCatalog().stream().map(p -> {
            PermissionDto dto = new PermissionDto(p);
            RolePermission rp = byPermId.get(p.getId());
            dto.setAssigned(
                    rp != null
                            && rp.isActive()
                            && Boolean.TRUE.equals(
                                    p.getActive()));
            if (rp != null)
                dto.setGrantedBy(rp.getGrantedBy());
            return dto;
        }).collect(Collectors.toList());
    }

    /**
     * Solo códigos de los permisos activos para un rol (para el JWT / frontend).
     */
    public List<String> getActivePermissionCodes(String roleName) {
                if (roleName == null) return java.util.Collections.emptyList();

                // Consultar versión del rol para validar cache
                Rol rol = rolesRepository.findByName(roleName);
                Long currentVersion = rol == null ? null : rol.getPermissionsVersion();

                CachedPermissions cached = permissionsCache.get(roleName);
                if (cached != null && java.util.Objects.equals(cached.version, currentVersion)) {
                        return cached.codes;
                }

                java.util.List<String> codes = rolePermissionRepository.findActivePermissionCodesByRoleName(roleName);
                codes = restrictClientPermissions(roleName, codes);
                permissionsCache.put(roleName, new CachedPermissions(codes == null ? java.util.List.of() : codes, currentVersion));
                return codes == null ? java.util.List.of() : codes;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Catálogo agrupado
    // ─────────────────────────────────────────────────────────────────────────

    /**
     * Devuelve el catálogo completo de permisos agrupado por módulo y categoría.
     * Cuando se proporciona roleName, cada permiso lleva el estado de asignación.
     */
    public List<PermissionCatalogDto> getCatalog(String roleName) {
        List<Permisos> all = permisosRepository.findCatalog();

        Map<Long, RolePermission> roleMap = new HashMap<>();
        if (roleName != null) {
            rolePermissionRepository.findByRoleName(roleName)
                    .forEach(rp -> roleMap.put(rp.getPermission().getId(), rp));
        }

        // Agrupar por módulo
        Map<String, Map<String, List<PermissionDto>>> tree = new LinkedHashMap<>();
        for (Permisos p : all) {
            PermissionDto dto = new PermissionDto(p);
            if (roleName != null) {
                RolePermission rp = roleMap.get(p.getId());
                dto.setAssigned(
        rp != null
                && rp.isActive()
                && Boolean.TRUE.equals(
                        p.getActive()
                )
);
                if (rp != null)
                    dto.setGrantedBy(rp.getGrantedBy());
            }
            String cat = p.getCategoryKey() != null ? p.getCategoryKey() : "__default__";
            tree.computeIfAbsent(p.getModuleKey(), k -> new LinkedHashMap<>())
                    .computeIfAbsent(cat, k -> new ArrayList<>())
                    .add(dto);
        }

        List<PermissionCatalogDto> result = new ArrayList<>();
        tree.forEach((moduleKey, catMap) -> {
            PermissionCatalogDto mod = new PermissionCatalogDto(moduleKey, toModuleLabel(moduleKey));
            catMap.forEach((catKey, perms) -> {
                PermissionCatalogDto.CategoryGroup group = new PermissionCatalogDto.CategoryGroup(catKey);
                group.setPermissions(perms);
                mod.getCategories().add(group);
            });
            result.add(mod);
        });
        return result;
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Actualización masiva de permisos de un rol
    // ─────────────────────────────────────────────────────────────────────────

    @Transactional
    public void updateRolePermissions(String roleName, List<RolePermissionBulkDto> changes,
            String changedBy) {
        Rol rol = rolesRepository.findByName(roleName);
        if (rol == null)
            throw new IllegalArgumentException("Rol no encontrado: " + roleName);

        for (RolePermissionBulkDto dto : changes) {
            Permisos permiso = findOrCreateEcommercePermission(dto.getPermissionCode());
            if (permiso == null) {
                permiso = permisosRepository.findByCode(dto.getPermissionCode())
                        .orElseThrow(() -> new IllegalArgumentException(
                                "Permiso no encontrado: " + dto.getPermissionCode()));
            }

            Optional<RolePermission> existing = rolePermissionRepository.findByRoleNameAndPermissionCode(
                    roleName, dto.getPermissionCode());

            Boolean oldValue;
            if (existing.isPresent()) {
                RolePermission rp = existing.get();
                oldValue = rp.isActive();
                if (rp.isActive() != dto.isActive()) {
                    rp.setActive(dto.isActive());
                    rp.setGrantedBy(changedBy);
                    rp.setGrantedAt(LocalDateTime.now());
                    rolePermissionRepository.save(rp);
                    auditLogRepository.save(new PermissionAuditLog(
                            roleName, dto.getPermissionCode(), changedBy,
                            oldValue, dto.isActive(), dto.getReason()));
                }
            } else {
                oldValue = null;
                RolePermission rp = new RolePermission(rol, permiso, dto.isActive(), changedBy);
                rolePermissionRepository.save(rp);
                auditLogRepository.save(new PermissionAuditLog(
                        roleName, dto.getPermissionCode(), changedBy,
                        oldValue, dto.isActive(), dto.getReason()));
            }
        }

        // Incrementar versión del rol para invalidar cachés
        rol.incrementPermissionsVersion();
        rolesRepository.save(rol);
    }

    private Permisos findOrCreateEcommercePermission(String permissionCode) {
        if (!"ecommerce.read".equals(permissionCode)) {
            return null;
        }
        return permisosRepository.findByCode(permissionCode)
                .orElseGet(() -> permisosRepository.save(new Permisos(
                        "ecommerce.read",
                        "Ver Ecommerce",
                        "ecommerce",
                        null,
                        "read")));
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Helpers privados
    // ─────────────────────────────────────────────────────────────────────────

    private String resolveRoleName(Authentication auth) {
        return auth.getAuthorities().stream()
                .map(a -> a.getAuthority())
                .filter(a -> a.startsWith("ROLE_"))
                .findFirst()
                .map(a -> a.substring(5))
                .orElse(null);
    }

    private String toModuleLabel(String moduleKey) {
        return switch (moduleKey) {
            case "users" -> "Usuarios";
            case "inventory" -> "Inventario";
            case "ecommerce" -> "Ecommerce";
            case "clients" -> "Clientes";
            case "sales" -> "Ventas";
            case "orders" -> "Órdenes de Servicio";
            case "invoices" -> "Facturación Electrónica";
            case "audit" -> "Auditoría";
            case "config" -> "Configuración";
            case "reports" -> "Reportes";
            default -> moduleKey;
        };
    }

    /**
 * Construye las authorities efectivas de un rol.
 *
 * Siempre incluye:
 *
 *     ROLE_NOMBRE
 *
 * y adicionalmente todos los permisos activos:
 *
 *     users.read
 *     users.create
 *     inventory.read
 *     ...
 */
public Collection<? extends GrantedAuthority> getAuthoritiesForRole(
        String roleName) {

    if (roleName == null || roleName.isBlank()) {
        return Collections.emptyList();
    }

    Set<String> authorityNames =
            new LinkedHashSet<>();

    /*
     * Authority del rol.
     */
    authorityNames.add(
            "ROLE_" + roleName
    );

    /*
     * Authorities granulares provenientes de
     * role_permissions + permisos.
     */
    List<String> permissionCodes =
            rolePermissionRepository
                    .findActivePermissionCodesByRoleName(
                            roleName
                    );

    if (permissionCodes != null) {

        permissionCodes.stream()
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(code -> !code.isBlank())
                .filter(code -> !isRestrictedClientPermission(roleName, code))
                .forEach(authorityNames::add);
    }

    return authorityNames.stream()
            .map(
                    SimpleGrantedAuthority::new
            )
            .collect(
                    Collectors.toList()
            );
}

    private List<String> restrictClientPermissions(String roleName, List<String> codes) {
        if (codes == null || roleName == null || !roleName.equalsIgnoreCase("CLIENTE")) {
            return codes;
        }
        return codes.stream()
                .filter(code -> !isRestrictedClientPermission(roleName, code))
                .toList();
    }

    private boolean isRestrictedClientPermission(String roleName, String code) {
        return roleName != null
                && roleName.equalsIgnoreCase("CLIENTE")
                && !"ecommerce.read".equals(code);
    }

    /**
     * Genera variantes "alias" en español de un código de permiso.
     * Ejemplos: clients.read -> clientes.read, config.company.read -> sede.read
     */
    // No aliases: permissions are handled in English only. Frontend handles translations.
}
