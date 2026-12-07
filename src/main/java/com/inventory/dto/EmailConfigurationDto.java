package com.inventory.dto;

public record EmailConfigurationDto(
        String host,
        Integer port,
        String username,
        String senderEmail,
        String senderName,
        boolean startTls,
        boolean passwordConfigured,
        boolean configured) {
}