package com.inventory.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;

@Entity
public class DashboardConfig {

    @Id
    private String role;

    @Column(nullable = false)
    private String startScreen; // e.g. DASHBOARD, WELCOME, CUSTOM

    @Lob
    private String configJson; // optional JSON with layout/settings

    public DashboardConfig() {}

    public DashboardConfig(String role, String startScreen, String configJson) {
        this.role = role;
        this.startScreen = startScreen;
        this.configJson = configJson;
    }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getStartScreen() { return startScreen; }
    public void setStartScreen(String startScreen) { this.startScreen = startScreen; }

    public String getConfigJson() { return configJson; }
    public void setConfigJson(String configJson) { this.configJson = configJson; }
}
