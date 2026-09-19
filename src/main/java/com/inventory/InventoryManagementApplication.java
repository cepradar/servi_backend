package com.inventory;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class InventoryManagementApplication {
    public static void main(String[] args) {
        // Normalizar valores de DDL_AUTO no reconocidos por Hibernate 6.
        // En algunos entornos se usa `DDL_AUTO=auto`; Hibernate 6 no reconoce "auto".
        // Aquí mapeamos explícitamente "auto" -> "update" antes de inicializar Spring.
        try {
            String ddlEnv = System.getenv("DDL_AUTO");
            if (ddlEnv != null && ddlEnv.equalsIgnoreCase("auto")) {
                System.setProperty("DDL_AUTO", "update");
            }
        } catch (Exception ex) {
            // No detener el arranque por problemas leyendo variables de entorno
        }

        SpringApplication.run(InventoryManagementApplication.class, args);
    }
}

// Root application class for the Spring Boot application.
// This initializes the application context and starts the embedded Tomcat server.
