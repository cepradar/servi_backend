package com.inventory.service;

import com.inventory.dto.OrdenDeServicioDto;
import com.inventory.model.OrdenDeServicio;
import com.inventory.model.User;
import com.inventory.repository.OrdenDeServicioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrdenDeServicioAuthorizationTest {

    private OrdenDeServicioRepository repository;
    private OrdenDeServicioService service;
    private OrdenDeServicio order;

    @BeforeEach
    void setUp() {
        repository = mock(OrdenDeServicioRepository.class);
        service = new OrdenDeServicioService();
        ReflectionTestUtils.setField(service, "servicioRepository", repository);
        User assignedTechnician = new User();
        assignedTechnician.setUsername("assigned-tech");
        order = new OrdenDeServicio();
        order.setTecnicoAsignado(assignedTechnician);
        when(repository.findById("order-1")).thenReturn(Optional.of(order));
    }

    @Test
    void technicianCannotReadOrMutateAnOrderAssignedToAnotherTechnician() {
        assertThrows(AccessDeniedException.class,
                () -> service.validarAccesoOrden("order-1", "other-tech"));
        assertThrows(AccessDeniedException.class,
                () -> service.actualizarServicio("order-1", new OrdenDeServicioDto(), "other-tech", false));
        assertThrows(AccessDeniedException.class,
                () -> service.cambiarEstado("order-1", "REPARADO", "other-tech", false));
        assertThrows(AccessDeniedException.class,
                () -> service.entregarOrden("order-1", "other-tech", false));
        assertThrows(AccessDeniedException.class,
                () -> service.anularOrden("order-1", "other-tech", false));

        verify(repository, never()).save(order);
        verify(repository, never()).delete(order);
    }
}
