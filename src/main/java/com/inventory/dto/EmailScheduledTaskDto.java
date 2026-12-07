package com.inventory.dto;

import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public record EmailScheduledTaskDto(
        Long id,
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
        boolean enabled,
        LocalDateTime lastRunAt,
        String lastRunStatus,
        String lastRunMessage) {
}