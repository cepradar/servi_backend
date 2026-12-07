package com.inventory.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.inventory.model.EmailScheduledTask;
import com.inventory.model.OrdenDeServicio;
import com.inventory.model.User;
import com.inventory.model.UsuarioSede;
import com.inventory.model.Venta;
import com.inventory.repository.EmailScheduledTaskRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.UserRepository;
import com.inventory.repository.UsuarioSedeRepository;
import com.inventory.repository.VentaRepository;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
public class EmailTaskScheduler {

    private static final ZoneId BUSINESS_ZONE = ZoneId.of("America/Bogota");
    private static final TypeReference<List<String>> STRING_LIST = new TypeReference<>() {};

    private final EmailScheduledTaskRepository taskRepository;
    private final EmailConfigurationService emailConfiguration;
    private final EmailDeliveryService emailDelivery;
    private final OrdenDeServicioRepository ordenRepository;
    private final VentaRepository ventaRepository;
    private final UserRepository userRepository;
    private final UsuarioSedeRepository usuarioSedeRepository;
    private final ObjectMapper objectMapper;

    public EmailTaskScheduler(EmailScheduledTaskRepository taskRepository,
                              EmailConfigurationService emailConfiguration,
                              EmailDeliveryService emailDelivery,
                              OrdenDeServicioRepository ordenRepository,
                              VentaRepository ventaRepository,
                              UserRepository userRepository,
                              UsuarioSedeRepository usuarioSedeRepository,
                              ObjectMapper objectMapper) {
        this.taskRepository = taskRepository;
        this.emailConfiguration = emailConfiguration;
        this.emailDelivery = emailDelivery;
        this.ordenRepository = ordenRepository;
        this.ventaRepository = ventaRepository;
        this.userRepository = userRepository;
        this.usuarioSedeRepository = usuarioSedeRepository;
        this.objectMapper = objectMapper;
    }

    @Scheduled(cron = "0 * * * * *", zone = "America/Bogota")
    @Transactional
    public void ejecutarTareasVencidas() {
        LocalDateTime now = LocalDateTime.now(BUSINESS_ZONE).withSecond(0).withNano(0);
        taskRepository.findByEnabledTrue().stream().filter(task -> isDue(task, now))
                .forEach(task -> ejecutar(task, now));
    }

    @Transactional
    public void ejecutarAhora(Long taskId) {
        EmailScheduledTask task = taskRepository.findById(taskId)
                .orElseThrow(() -> new IllegalArgumentException("La tarea de correo no existe"));
        ejecutar(task, LocalDateTime.now(BUSINESS_ZONE).withSecond(0).withNano(0));
    }

    static boolean isDue(EmailScheduledTask task, LocalDateTime now) {
        LocalTime sendTime = task.getSendTime();
        if (sendTime == null || sendTime.getHour() != now.getHour() || sendTime.getMinute() != now.getMinute()) return false;
        if (task.getLastRunAt() != null && task.getLastRunAt().toLocalDate().equals(now.toLocalDate())) return false;
        return switch (task.getFrequency()) {
            case "DAILY" -> true;
            case "WEEKLY" -> task.getDayOfWeek() != null && task.getDayOfWeek() == now.getDayOfWeek().getValue();
            case "MONTHLY" -> task.getDayOfMonth() != null
                    && Math.min(task.getDayOfMonth(), YearMonth.from(now).lengthOfMonth()) == now.getDayOfMonth();
            default -> false;
        };
    }

    @Transactional
    public void ejecutar(EmailScheduledTask task, LocalDateTime now) {
        int sent = 0;
        try {
            JavaMailSender sender = emailConfiguration.crearSender();
            sent = switch (task.getTaskType()) {
                case "WARRANTY_NOTICE" -> enviarAvisosGarantia(sender, task, now.toLocalDate());
                case "BRANCH_REPORT" -> enviarReporteSede(sender, task, now.toLocalDate());
                case "CUSTOM_MESSAGE" -> enviarMensajePersonalizado(sender, task);
                default -> throw new IllegalArgumentException("Tipo de tarea no soportado");
            };
            task.setLastRunStatus("ENVIADO");
            task.setLastRunMessage("Envíos realizados: " + sent);
        } catch (Exception e) {
            task.setLastRunStatus("ERROR");
            task.setLastRunMessage(trimError(e));
        } finally {
            task.setLastRunAt(now);
            taskRepository.save(task);
        }
    }

    private int enviarAvisosGarantia(JavaMailSender sender, EmailScheduledTask task, LocalDate today) {
        LocalDate expiration = today.plusDays(task.getDaysBeforeWarranty());
        List<OrdenDeServicio> orders = ordenRepository.findGarantiasPorVencer(expiration, expiration);
        int sent = 0;
        for (OrdenDeServicio order : orders) {
            if (order.isNotificacionGarantia()) continue;
            if (task.getCodigoSede() != null && (order.getSede() == null
                    || !task.getCodigoSede().equals(order.getSede().getCodigoSede()))) continue;
            if (order.getCliente() == null || !emailDelivery.esCorreoValido(order.getCliente().getEmail())) continue;
            String customerName = (value(order.getCliente().getNombre()) + " " + value(order.getCliente().getApellido())).trim();
            String body = "Hola " + customerName + ",\n\nLa garantía del servicio para la orden " + order.getId()
                    + " vence el " + expiration + ". Si necesita asistencia, comuníquese con nuestra sede.\n\n"
                    + "Este mensaje fue generado automáticamente.";
            send(sender, order.getCliente().getEmail(), "Próximo vencimiento de garantía - " + order.getId(), body);
                order.setNotificacionGarantia(true);
                ordenRepository.save(order);
            sent++;
        }
        return sent;
    }

    private int enviarReporteSede(JavaMailSender sender, EmailScheduledTask task, LocalDate today) {
        DateRange range = previousPeriod(task.getFrequency(), today);
        LocalDateTime start = range.start().atStartOfDay();
        LocalDateTime end = range.end().atTime(LocalTime.MAX);
        List<OrdenDeServicio> orders = ordenRepository.findBySedeCodigoSedeAndFechaIngresoBetween(
                task.getCodigoSede(), start, end);
        List<Venta> sales = ventaRepository.findBySedeCodigoSedeAndFechaBetweenAndActivoTrue(
                task.getCodigoSede(), start, end);
        Map<String, Long> ordersByStatus = new LinkedHashMap<>();
        orders.forEach(order -> ordersByStatus.merge(order.getEstado() == null ? "SIN ESTADO" : order.getEstado().getNombre(), 1L, Long::sum));
        BigDecimal salesTotal = sales.stream().map(Venta::getTotalVenta).reduce(BigDecimal.ZERO, BigDecimal::add);
        StringBuilder body = new StringBuilder("Reporte administrativo de sede ")
                .append(task.getCodigoSede()).append("\nPeríodo: ").append(range.start()).append(" a ").append(range.end())
                .append("\n\nÓrdenes de servicio: ").append(orders.size());
        ordersByStatus.forEach((status, count) -> body.append("\n- ").append(status).append(": ").append(count));
        body.append("\n\nVentas: ").append(sales.size()).append("\nTotal vendido: ").append(salesTotal);
        int sent = 0;
        for (String email : resolveRecipients(task)) {
            send(sender, email, "Reporte administrativo - Sede " + task.getCodigoSede(), body.toString());
            sent++;
        }
        return sent;
    }

    private int enviarMensajePersonalizado(JavaMailSender sender, EmailScheduledTask task) {
        int sent = 0;
        for (String email : resolveRecipients(task)) {
            send(sender, email, task.getSubject(), task.getMessage());
            sent++;
        }
        return sent;
    }

    private Set<String> resolveRecipients(EmailScheduledTask task) {
        Set<String> usernames = new LinkedHashSet<>(readList(task.getRecipientUsernames()));
        List<String> roles = readList(task.getRecipientRoles());
        if (!roles.isEmpty()) userRepository.findActiveByRoleNames(roles).forEach(user -> usernames.add(user.getUsername()));
        Set<String> activeAtBranch = null;
        if (task.getCodigoSede() != null) {
            activeAtBranch = new LinkedHashSet<>();
            for (UsuarioSede link : usuarioSedeRepository.findActivasByCodigoSede(task.getCodigoSede())) {
                activeAtBranch.add(link.getUsuario().getUsername());
            }
        }
        Set<String> emails = new LinkedHashSet<>();
        for (User user : userRepository.findAllById(usernames)) {
            if (!user.isActivo() || !emailDelivery.esCorreoValido(user.getEmail())) continue;
            if (activeAtBranch != null && !activeAtBranch.contains(user.getUsername())) continue;
            emails.add(user.getEmail().trim());
        }
        return emails;
    }

    private void send(JavaMailSender sender, String destination, String subject, String body) {
        emailDelivery.enviarTexto(destination, subject, body);
    }

    private List<String> readList(String json) {
        try {
            return json == null || json.isBlank() ? List.of() : objectMapper.readValue(json, STRING_LIST);
        } catch (Exception e) {
            throw new IllegalStateException("No se pudieron leer los destinatarios de la tarea", e);
        }
    }

    private DateRange previousPeriod(String frequency, LocalDate today) {
        return switch (frequency) {
            case "DAILY" -> new DateRange(today.minusDays(1), today.minusDays(1));
            case "WEEKLY" -> {
                LocalDate end = today.with(DayOfWeek.MONDAY).minusDays(1);
                yield new DateRange(end.minusDays(6), end);
            }
            case "MONTHLY" -> {
                YearMonth previous = YearMonth.from(today).minusMonths(1);
                yield new DateRange(previous.atDay(1), previous.atEndOfMonth());
            }
            default -> throw new IllegalArgumentException("Frecuencia no válida para el reporte");
        };
    }

    private String trimError(Exception e) {
        String message = e.getMessage();
        String result = e.getClass().getSimpleName() + (hasText(message) ? ": " + message : "");
        return result.length() > 500 ? result.substring(0, 500) : result;
    }

    private static String value(String value) { return value == null ? "" : value; }
    private static boolean hasText(String value) { return value != null && !value.isBlank(); }
    private record DateRange(LocalDate start, LocalDate end) {}
}