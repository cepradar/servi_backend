package com.inventory.dto;

import java.util.List;

public record EmailOptionsDto(List<UserOption> users, List<String> roles, List<BranchOption> sedes) {
    public record UserOption(String username, String email, String role) {}
    public record BranchOption(String codigoSede, String nombre) {}
}