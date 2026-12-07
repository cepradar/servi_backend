package com.inventory.service;

import com.inventory.model.EmailScheduledTask;
import com.inventory.model.Cliente;
import com.inventory.model.OrdenDeServicio;
import com.inventory.repository.EmailScheduledTaskRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.repository.UserRepository;
import com.inventory.repository.UsuarioSedeRepository;
import com.inventory.repository.VentaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.mail.javamail.JavaMailSender;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EmailTaskSchedulerTest {

    @Test
    void dailyTaskIsDueAtConfiguredTimeOnlyOncePerDay() {
        EmailScheduledTask task = task("DAILY", 17, 30);
        LocalDateTime runTime = LocalDateTime.of(2026, 12, 6, 17, 30);

        assertTrue(EmailTaskScheduler.isDue(task, runTime));
        task.setLastRunAt(runTime.minusMinutes(1));
        assertFalse(EmailTaskScheduler.isDue(task, runTime));
        assertFalse(EmailTaskScheduler.isDue(task, runTime.plusMinutes(1)));
    }

    @Test
    void weeklyTaskRunsOnlyOnConfiguredIsoWeekday() {
        EmailScheduledTask task = task("WEEKLY", 9, 0);
        task.setDayOfWeek(7);

        assertTrue(EmailTaskScheduler.isDue(task, LocalDateTime.of(2026, 12, 6, 9, 0)));
        assertFalse(EmailTaskScheduler.isDue(task, LocalDateTime.of(2026, 12, 7, 9, 0)));
    }

    @Test
    void monthlyDayThirtyOneRunsOnLastDayOfShortMonth() {
        EmailScheduledTask task = task("MONTHLY", 8, 15);
        task.setDayOfMonth(31);

        assertTrue(EmailTaskScheduler.isDue(task, LocalDateTime.of(2026, 2, 28, 8, 15)));
        assertFalse(EmailTaskScheduler.isDue(task, LocalDateTime.of(2026, 2, 27, 8, 15)));
    }

    @Test
    void warrantyTaskSkipsAnInvalidClientEmailWithoutFailing() {
        EmailScheduledTaskRepository tasks = mock(EmailScheduledTaskRepository.class);
        EmailConfigurationService configuration = mock(EmailConfigurationService.class);
        EmailDeliveryService delivery = mock(EmailDeliveryService.class);
        OrdenDeServicioRepository orders = mock(OrdenDeServicioRepository.class);
        JavaMailSender sender = mock(JavaMailSender.class);
        LocalDate today = LocalDate.of(2026, 12, 6);
        LocalDate expiration = today.plusDays(7);
        Cliente client = new Cliente();
        client.setEmail("correo-invalido");
        OrdenDeServicio order = new OrdenDeServicio();
        order.setCliente(client);
        EmailScheduledTask task = new EmailScheduledTask();
        task.setTaskType("WARRANTY_NOTICE");
        task.setDaysBeforeWarranty(7);

        when(configuration.crearSender()).thenReturn(sender);
        when(orders.findGarantiasPorVencer(expiration, expiration)).thenReturn(List.of(order));
        when(delivery.esCorreoValido("correo-invalido")).thenReturn(false);

        EmailTaskScheduler scheduler = new EmailTaskScheduler(tasks, configuration, delivery, orders,
                mock(VentaRepository.class), mock(UserRepository.class), mock(UsuarioSedeRepository.class),
                new ObjectMapper());
        scheduler.ejecutar(task, today.atTime(8, 0));

        verify(delivery, never()).enviarTexto(anyString(), anyString(), anyString());
        assertEquals("ENVIADO", task.getLastRunStatus());
        assertEquals("Envíos realizados: 0", task.getLastRunMessage());
    }

    private EmailScheduledTask task(String frequency, int hour, int minute) {
        EmailScheduledTask task = new EmailScheduledTask();
        task.setFrequency(frequency);
        task.setSendTime(LocalTime.of(hour, minute));
        return task;
    }
}