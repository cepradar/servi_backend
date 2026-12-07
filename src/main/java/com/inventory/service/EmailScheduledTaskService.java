package com.inventory.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.dto.EmailScheduledTaskDto;
import com.inventory.dto.EmailScheduledTaskRequest;
import com.inventory.model.EmailScheduledTask;
import com.inventory.repository.EmailScheduledTaskRepository;
import com.inventory.repository.SedeRepository;
import com.inventory.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

@Service
public class EmailScheduledTaskService {

    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final EmailScheduledTaskRepository repository;
    private final SedeRepository sedeRepository;
    private final UserRepository userRepository;
    private final ObjectMapper objectMapper;

    public EmailScheduledTaskService(EmailScheduledTaskRepository repository, SedeRepository sedeRepository,
                                     UserRepository userRepository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.sedeRepository = sedeRepository;
        this.userRepository = userRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional(readOnly = true)
    public List<EmailScheduledTaskDto> listar() {
        return repository.findAllByOrderByIdDesc().stream().map(this::toDto).toList();
    }

    @Transactional
    public EmailScheduledTaskDto crear(EmailScheduledTaskRequest request) {
        validate(request);
        EmailScheduledTask task = new EmailScheduledTask();
        apply(task, request);
        return toDto(repository.save(task));
    }

    @Transactional
    public EmailScheduledTaskDto actualizar(Long id, EmailScheduledTaskRequest request) {
        validate(request);
        EmailScheduledTask task = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("La tarea de correo no existe"));
        apply(task, request);
        return toDto(repository.save(task));
    }

    @Transactional
    public void eliminar(Long id) {
        if (!repository.existsById(id)) throw new IllegalArgumentException("La tarea de correo no existe");
        repository.deleteById(id);
    }

    private void validate(EmailScheduledTaskRequest request) {
        if (request == null || !hasText(request.name()) || request.name().trim().length() > 120
                || request.sendTime() == null) {
            throw new IllegalArgumentException("Nombre y hora de envío son obligatorios");
        }
        String type = normalize(request.taskType());
        String frequency = normalize(request.frequency());
        if (!List.of("WARRANTY_NOTICE", "BRANCH_REPORT", "CUSTOM_MESSAGE").contains(type)) {
            throw new IllegalArgumentException("Tipo de tarea no válido");
        }
        if (!List.of("DAILY", "WEEKLY", "MONTHLY").contains(frequency)) {
            throw new IllegalArgumentException("Frecuencia no válida");
        }
        if ("WEEKLY".equals(frequency) && (request.dayOfWeek() == null
                || request.dayOfWeek() < 1 || request.dayOfWeek() > 7)) {
            throw new IllegalArgumentException("Seleccione el día de la semana");
        }
        if ("MONTHLY".equals(frequency) && (request.dayOfMonth() == null
                || request.dayOfMonth() < 1 || request.dayOfMonth() > 31)) {
            throw new IllegalArgumentException("Seleccione el día del mes");
        }
        if ("WARRANTY_NOTICE".equals(type)) {
            int days = request.daysBeforeWarranty() == null ? 7 : request.daysBeforeWarranty();
            if (days < 1 || days > 365) throw new IllegalArgumentException("Los días de anticipación deben estar entre 1 y 365");
        }
        if ("BRANCH_REPORT".equals(type) && !hasText(request.codigoSede())) {
            throw new IllegalArgumentException("Seleccione la sede del reporte");
        }
        if (hasText(request.codigoSede()) && !sedeRepository.existsById(request.codigoSede().trim())) {
            throw new IllegalArgumentException("La sede seleccionada no existe");
        }
        if ("CUSTOM_MESSAGE".equals(type) && (!hasText(request.subject()) || !hasText(request.message()))) {
            throw new IllegalArgumentException("El asunto y el mensaje son obligatorios para una tarea personalizada");
        }
        if (!"WARRANTY_NOTICE".equals(type)
                && normalizeList(request.recipientRoles()).isEmpty()
                && normalizeList(request.recipientUsernames()).isEmpty()) {
            throw new IllegalArgumentException("Seleccione al menos un rol o usuario destinatario");
        }
        for (String username : normalizeList(request.recipientUsernames())) {
            if (!userRepository.existsById(username)) {
                throw new IllegalArgumentException("Uno de los usuarios destinatarios no existe");
            }
        }
    }

    private void apply(EmailScheduledTask task, EmailScheduledTaskRequest request) {
        task.setName(request.name().trim());
        task.setTaskType(normalize(request.taskType()));
        task.setFrequency(normalize(request.frequency()));
        task.setSendTime(request.sendTime().withSecond(0).withNano(0));
        task.setDayOfWeek(request.dayOfWeek());
        task.setDayOfMonth(request.dayOfMonth());
        task.setCodigoSede(trimToNull(request.codigoSede()));
        task.setDaysBeforeWarranty(request.daysBeforeWarranty() == null ? 7 : request.daysBeforeWarranty());
        task.setSubject(trimToNull(request.subject()));
        task.setMessage(trimToNull(request.message()));
        task.setRecipientRoles(writeList(normalizeList(request.recipientRoles())));
        task.setRecipientUsernames(writeList(normalizeList(request.recipientUsernames())));
        task.setEnabled(request.enabled() == null || request.enabled());
    }

    private EmailScheduledTaskDto toDto(EmailScheduledTask task) {
        return new EmailScheduledTaskDto(task.getId(), task.getName(), task.getTaskType(), task.getFrequency(),
                task.getSendTime(), task.getDayOfWeek(), task.getDayOfMonth(), task.getCodigoSede(),
                task.getDaysBeforeWarranty(), task.getSubject(), task.getMessage(),
                readList(task.getRecipientRoles()), readList(task.getRecipientUsernames()), task.isEnabled(),
                task.getLastRunAt(), task.getLastRunStatus(), task.getLastRunMessage());
    }

    private String writeList(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudieron guardar los destinatarios", e);
        }
    }

    private List<String> readList(String json) {
        try {
            return json == null || json.isBlank() ? List.of() : objectMapper.readValue(json, STRING_LIST);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudieron leer los destinatarios de la tarea", e);
        }
    }

    private static List<String> normalizeList(List<String> values) {
        return values == null ? List.of() : values.stream().filter(EmailScheduledTaskService::hasText)
                .map(String::trim).distinct().toList();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toUpperCase(Locale.ROOT);
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}