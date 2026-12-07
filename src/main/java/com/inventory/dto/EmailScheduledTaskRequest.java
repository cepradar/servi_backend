package com.inventory.dto;

import java.time.LocalTime;
import java.util.List;

public record EmailScheduledTaskRequest(
        String name,
        String taskType,
        String frequency,
        LocalTime sendTime,
        Integer dayOfWeek,
        Integer dayOfMonth,
        String codigoSede,
        Integer daysBeforeWarranty,
        String subject,
        String message,
        List<String> recipientRoles,
        List<String> recipientUsernames,
        Boolean enabled) {
}