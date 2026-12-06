package com.inventory.service;

import com.inventory.model.EnvaseFacturacion;
import com.inventory.model.Sede;
import com.inventory.repository.EnvaseFacturacionRepository;
import com.inventory.repository.FacturaRepository;
import com.inventory.repository.SedeRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnvaseFacturacionServiceTest {

    @Mock EnvaseFacturacionRepository repository;
    @Mock SedeRepository sedeRepository;
    @Mock FacturaRepository facturaRepository;
    @InjectMocks EnvaseFacturacionService service;

    @Test
    void sedeSinEnvaseNoUsaNingunValorPorDefecto() {
        Sede sede = new Sede("SP", "SERVI PRADA");
        when(sedeRepository.findById("SP")).thenReturn(Optional.of(sede));

        FacturacionDeshabilitadaException exception = assertThrows(
                FacturacionDeshabilitadaException.class,
                () -> service.resolverParaSede("SP"));

        assertEquals("La sede SP no tiene habilitada la facturación electrónica.", exception.getMessage());
    }

    @Test
    void sedeUsaExclusivamenteElEnvaseAsignadoYValidado() {
        EnvaseFacturacion envase = new EnvaseFacturacion();
        envase.setCodigo("DIAN-SP");
        envase.setNombre("SERVI PRADA DIAN");
        envase.setRazonSocial("SERVI PRADA");
        envase.setNit("900000000");
        envase.setDireccion("Calle 1");
        envase.setCiudad("Barranquilla");
        envase.setResponsabilidadFiscal("O-48");
        envase.setClaveTecnica("CLAVE-TECNICA-TEST");
        envase.setVigenciaDesde(LocalDate.now().minusDays(1));
        envase.setVigenciaHasta(LocalDate.now().plusYears(1));
        envase.setPrefijo("SETT");
        envase.setConsecutivo(100);
        envase.setRangoDesde(101);
        envase.setRangoHasta(1000);
        envase.setResolucionNumero("18764000000000");
        envase.setResolucionFecha(LocalDate.now());
        envase.setVigenciaMeses(12);
        envase.setActivo(true);
        envase.setHabilitado(true);
        Sede sede = new Sede("SP", "SERVI PRADA");
        sede.setEnvaseFacturacion(envase);
        when(sedeRepository.findById("SP")).thenReturn(Optional.of(sede));

        assertEquals(envase, service.resolverParaSede("SP"));
        assertEquals("SETT", service.resolverParaSede("SP").getPrefijo());
    }
}
