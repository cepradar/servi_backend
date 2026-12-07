package com.inventory.config;

import com.inventory.model.Permisos;
import com.inventory.model.RolePermission;
import com.inventory.model.Rol;
import com.inventory.repository.PermisosRepository;
import com.inventory.repository.RolePermissionRepository;
import com.inventory.repository.RolesRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
@Order(20)
public class PermisosInitializer implements CommandLineRunner {

    @Autowired
    private PermisosRepository permisosRepo;
    @Autowired
    private RolePermissionRepository rolePermissionRepo;
    @Autowired
    private RolesRepository rolesRepo;

    /**
     * Catálogo base de permisos granulares.
     * Cada entry: { code, label, moduleKey, categoryKey, actionKey }
     */
    private static final List<String[]> CATALOG = List.of(
            // users
            new String[] { "users.read", "Ver usuarios", "users", "management", "read" },
            new String[] { "users.create", "Crear usuarios", "users", "management", "create" },
            new String[] { "users.update", "Editar usuarios", "users", "management", "update" },
            new String[] { "users.delete", "Eliminar usuarios", "users", "management", "delete" },
            new String[] { "users.reset_password", "Resetear contraseña", "users", "management", "reset_password" },
            new String[] { "users.assign_role", "Asignar roles", "users", "management", "assign_role" },
            // inventory
            new String[] { "inventory.read", "Ver inventario", "inventory", null, "read" },
            new String[] { "inventory.create", "Agregar productos", "inventory", null, "create" },
            new String[] { "inventory.update", "Editar productos", "inventory", null, "update" },
            new String[] { "inventory.delete", "Eliminar productos", "inventory", null, "delete" },
            new String[] { "inventory.export", "Exportar inventario", "inventory", null, "export" },
            // ecommerce
            new String[] { "ecommerce.read", "Ver Ecommerce", "ecommerce", null, "read" },
            // clients
            new String[] { "clients.read", "Ver clientes", "clients", null, "read" },
            new String[] { "clients.create", "Crear clientes", "clients", null, "create" },
            new String[] { "clients.update", "Editar clientes", "clients", null, "update" },
            new String[] { "clients.delete", "Eliminar clientes", "clients", null, "delete" },
            // sales
            new String[] { "sales.read", "Ver ventas", "sales", null, "read" },
            new String[] { "sales.create", "Registrar ventas", "sales", null, "create" },
            new String[] { "sales.invoice.pdf", "Generar factura PDF", "sales", "documents", "invoice.pdf" },
            new String[] { "sales.delete", "Anular ventas", "sales", null, "delete" },
            // orders
            new String[] { "orders.read", "Ver órdenes de servicio", "orders", null, "read" },
            new String[] { "orders.create", "Crear órdenes de servicio", "orders", null, "create" },
            new String[] { "orders.update", "Editar órdenes de servicio", "orders", null, "update" },
            new String[] { "orders.delete", "Eliminar órdenes", "orders", null, "delete" },
            new String[] { "orders.assign_tech", "Asignar técnico", "orders", null, "assign_tech" },
            new String[] { "orders.pdf", "Generar PDF de orden", "orders", "documents", "pdf" },
            new String[] { "orders.void", "Anular órdenes", "orders", null, "void" },
            // facturación electrónica
            new String[] { "invoices.read", "Ver facturas electrónicas", "invoices", null, "read" },
            new String[] { "invoices.create", "Emitir facturas electrónicas", "invoices", null, "create" },
            new String[] { "invoices.update", "Editar / reintentar facturas", "invoices", null, "update" },
            new String[] { "invoices.delete", "Eliminar facturas", "invoices", null, "delete" },
            new String[] { "invoices.pdf", "Descargar PDF de factura", "invoices", "documents", "pdf" },
            new String[] { "invoices.xml", "Descargar XML de factura", "invoices", "documents", "xml" },
            new String[] { "invoices.resend", "Reintentar envío a la DIAN", "invoices", null, "resend" },
            new String[] { "invoices.email", "Enviar factura por correo", "invoices", null, "email" },
            // audit
            new String[] { "audit.read", "Ver auditoría", "audit", null, "read" },
            new String[] { "audit.export", "Exportar auditoría", "audit", null, "export" },
            // config — tipos de usuarios (roles)
            new String[] { "config.user-types.read", "Ver tipos de usuarios", "config", "user-types", "read" },
            new String[] { "config.user-types.create", "Crear tipos de usuarios", "config", "user-types", "create" },
            new String[] { "config.user-types.update", "Editar tipos de usuarios", "config", "user-types", "update" },
            new String[] { "config.user-types.delete", "Eliminar tipos de usuarios", "config", "user-types", "delete" },
            // config — tipos de documento
            new String[] { "config.document-types.read", "Ver tipos de documento", "config", "document-types", "read" },
            new String[] { "config.document-types.create", "Crear tipos de documento", "config", "document-types",
                    "create" },
            new String[] { "config.document-types.update", "Editar tipos de documento", "config", "document-types",
                    "update" },
            new String[] { "config.document-types.delete", "Eliminar tipos de documento", "config", "document-types",
                    "delete" },
            // config — categorías de electrodomésticos
            new String[] { "config.appliance-cat.read", "Ver categorías de electrodomésticos", "config",
                    "appliance-cat", "read" },
            new String[] { "config.appliance-cat.create", "Crear categorías de electrodomésticos", "config",
                    "appliance-cat", "create" },
            new String[] { "config.appliance-cat.update", "Editar categorías de electrodomésticos", "config",
                    "appliance-cat", "update" },
            new String[] { "config.appliance-cat.delete", "Eliminar categorías de electrodomésticos", "config",
                    "appliance-cat", "delete" },
            // config — categorías de productos
            new String[] { "config.product-cat.read", "Ver categorías de productos", "config", "product-cat", "read" },
            new String[] { "config.product-cat.create", "Crear categorías de productos", "config", "product-cat",
                    "create" },
            new String[] { "config.product-cat.update", "Editar categorías de productos", "config", "product-cat",
                    "update" },
            new String[] { "config.product-cat.delete", "Eliminar categorías de productos", "config", "product-cat",
                    "delete" },
            // config — categorías de servicios
            new String[] { "config.service-cat.read", "Ver categorías de servicios", "config", "service-cat", "read" },
            new String[] { "config.service-cat.create", "Crear categorías de servicios", "config", "service-cat", "create" },
            new String[] { "config.service-cat.update", "Editar categorías de servicios", "config", "service-cat", "update" },
            new String[] { "config.service-cat.delete", "Eliminar categorías de servicios", "config", "service-cat", "delete" },
            // config — permisos por rol
            new String[] { "config.roles.read", "Ver permisos por rol", "config", "roles", "read" },
            new String[] { "config.roles.write", "Gestionar permisos por rol", "config", "roles", "write" },
            // permiso para leer el catálogo de permisos (necesario para /api/permissions/me)
            new String[] { "permissions.read", "Ver catálogo de permisos", "config", "permissions", "read" },
            // config — empresa
            new String[] { "config.company.read", "Ver configuración empresa", "config", "company", "read" },
            new String[] { "config.company.write", "Editar configuración empresa", "config", "company", "write" },
            // config — reportes (plantillas); códigos reports.* se mantienen para no romper
            // guards existentes
            new String[] { "reports.read", "Ver reportes", "config", "reports", "read" },
            new String[] { "reports.download", "Descargar plantillas", "config", "reports", "download" },
            new String[] { "reports.upload", "Subir plantillas", "config", "reports", "upload" },
            new String[] { "reports.update", "Reemplazar plantillas", "config", "reports", "update" },
            new String[] { "reports.toggle", "Activar/Desactivar plantillas", "config", "reports", "toggle" },
            new String[] { "reports.delete", "Eliminar plantillas", "config", "reports", "delete" },
            new String[] { "reports.export", "Exportar reportes", "config", "reports", "export" },
            new String[] { "reports.preview", "Vista previa de reportes", "config", "reports", "preview" },
            // services — dominio independiente de servicios técnicos
            new String[] { "services.read", "Ver servicios", "services", null, "read" },
            new String[] { "services.create", "Crear servicios", "services", null, "create" },
            new String[] { "services.update", "Editar servicios", "services", null, "update" },
            new String[] { "services.delete", "Eliminar servicios", "services", null, "delete" },
            // config — sedes
            new String[] { "config.sedes.read", "Ver sedes", "config", "sedes", "read" },
            new String[] { "config.sedes.create", "Crear sedes", "config", "sedes", "create" },
            new String[] { "config.sedes.update", "Editar sedes", "config", "sedes", "update" },
            new String[] { "config.sedes.delete", "Eliminar sedes", "config", "sedes", "delete" },
            new String[] { "config.sedes.toggle", "Activar/desactivar sedes", "config", "sedes", "toggle" },
            // config — proveedores
            new String[] { "config.proveedores.read", "Ver proveedores", "config", "proveedores", "read" },
            new String[] { "config.proveedores.create", "Crear proveedores", "config", "proveedores", "create" },
            new String[] { "config.proveedores.update", "Editar proveedores", "config", "proveedores", "update" },
            new String[] { "config.proveedores.delete", "Eliminar proveedores", "config", "proveedores", "delete" },
            // inventory — stock por sede
            new String[] { "inventory.stock.read", "Ver stock por sede", "inventory", "stock", "read" },
            new String[] { "inventory.stock.update", "Ajustar stock por sede", "inventory", "stock", "update" },
            // config — configuración global
            new String[] { "config.global.read", "Ver configuración global", "config", "global", "read" },
            new String[] { "config.global.write", "Editar configuración global", "config", "global", "write" },
            // config — facturación (activación, prefijo y consecutivo)
            new String[] { "config.billing.read", "Ver configuración de facturación", "config", "billing", "read" },
            new String[] { "config.billing.write", "Editar configuración de facturación", "config", "billing",
                    "write" },
            // config — correo masivo
            new String[] { "config.email.read", "Ver configuración de correo", "config", "email", "read" },
            new String[] { "config.email.write", "Gestionar correo y tareas", "config", "email", "write" });

    /** Permisos asignados por defecto a cada rol */
    private static final Map<String, List<String>> ROLE_DEFAULTS = Map.of(
            "ADMIN", CATALOG.stream().map(e -> e[0]).toList(),
            "TECNICO", List.of("inventory.read", "clients.read", "clients.create", "clients.update",
                    "sales.read", "sales.create", "sales.invoice.pdf",
                    "orders.read", "orders.create", "orders.update", "orders.assign_tech",
                    "orders.pdf", "audit.read",
                    "reports.read", "reports.preview",
                    "services.read",
                    "config.user-types.read", "config.appliance-cat.read", "config.product-cat.read",
                    "config.service-cat.read"),
            "CLIENTE", List.of("ecommerce.read"));

    @Override
    public void run(String... args) {
        // 1. Seed del catálogo de permisos — upsert: inserta si no existe, actualiza si
        // cambió moduleKey/categoryKey
        for (String[] entry : CATALOG) {
            permisosRepo.findByCode(entry[0]).ifPresentOrElse(
                    existing -> {
                        boolean changed = !Objects.equals(existing.getLabel(), entry[1]) ||
                                !Objects.equals(existing.getModuleKey(), entry[2]) ||
                                !Objects.equals(existing.getCategoryKey(), entry[3]) ||
                                !Objects.equals(existing.getActionKey(), entry[4]);
                        if (changed) {
                            existing.setLabel(entry[1]);
                            existing.setModuleKey(entry[2]);
                            existing.setCategoryKey(entry[3]);
                            existing.setActionKey(entry[4]);
                            permisosRepo.save(existing);
                        }
                    },
                    () -> permisosRepo.save(
                            new Permisos(entry[0], entry[1], entry[2], entry[3], entry[4])));
        }

        // 2. Sincronizar asignaciones por rol
        for (Map.Entry<String, List<String>> roleEntry : ROLE_DEFAULTS.entrySet()) {
            String roleName = roleEntry.getKey();
            List<String> activeCodes = roleEntry.getValue();
            Rol role = rolesRepo.findByName(roleName);
            if (role == null)
                continue;

            boolean added = false;
            for (String[] entry : CATALOG) {
                String code = entry[0];
                Permisos permiso = permisosRepo.findByCode(code).orElse(null);
                if (permiso == null)
                    continue;

                if (rolePermissionRepo.findByRoleNameAndPermissionCode(roleName, code).isEmpty()) {
                    rolePermissionRepo.save(new RolePermission(role, permiso, activeCodes.contains(code), "system"));
                    added = true;
                }
            }
            // Invalida la caché de permisos del rol para que los nuevos se apliquen sin re-login del rol
            if (added) {
                role.incrementPermissionsVersion();
                rolesRepo.save(role);
            }
        }
    }
}