package com.inventory.dto;

public record EmailConfigurationRequest(
        String host,
        Integer port,
        String username,
        String password,
        String senderEmail,
        String senderName,
        Boolean startTls) {
}