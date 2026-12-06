package com.inventory.service;

import com.inventory.model.CategoriaElectrodomestico;
import com.inventory.model.Servicio;
import com.inventory.repository.CategoriaElectrodomesticoRepository;
import com.inventory.repository.CategoriaServicioRepository;
import com.inventory.repository.ServicioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ServicioServiceTest {

    @Mock ServicioRepository servicioRepository;
    @Mock CategoriaElectrodomesticoRepository categoriaElectrodomesticoRepository;
    @Mock CategoriaServicioRepository categoriaServicioRepository;
    @InjectMocks ServicioService servicioService;

    @Test
    void listaServiciosEspecificosYGeneralesParaElElectrodomestico() {
        CategoriaElectrodomestico lavadoras = new CategoriaElectrodomestico("LAVADORA");
        Servicio especifico = servicio("SRV-L", "Cambio de bomba", lavadoras);
        Servicio general = servicio("SRV-G", "Diagnóstico general", null);
        when(servicioRepository.findActivosParaElectrodomestico("Lavadora"))
                .thenReturn(List.of(especifico, general));

        var resultado = servicioService.listarActivosParaElectrodomestico("Lavadora");

        assertEquals(List.of("SRV-L", "SRV-G"), resultado.stream()
                .map(item -> item.getCodigo())
                .toList());
    }

    @Test
    void sinEspecificarSoloIncluyeServiciosGlobales() {
        Servicio especifico = servicio("SRV-L", "Cambio de bomba", new CategoriaElectrodomestico("LAVADORA"));
        Servicio general = servicio("SRV-G", "Diagnóstico general", null);
        when(servicioRepository.findByActivoTrueOrderByNombreAsc())
                .thenReturn(List.of(especifico, general));

        var resultado = servicioService.listarActivosParaElectrodomestico("SIN ESPECIFICAR");

        assertEquals(List.of("SRV-G"), resultado.stream().map(item -> item.getCodigo()).toList());
    }

    private static Servicio servicio(String codigo, String nombre, CategoriaElectrodomestico categoria) {
        Servicio servicio = new Servicio();
        servicio.setCodigo(codigo);
        servicio.setNombre(nombre);
        servicio.setCategoriaElectrodomestico(categoria);
        servicio.setActivo(true);
        return servicio;
    }
}
