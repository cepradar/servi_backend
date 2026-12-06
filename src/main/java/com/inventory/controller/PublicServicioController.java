package com.inventory.controller;

import com.inventory.repository.ServicioRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public/servicios")
public class PublicServicioController {

    private final ServicioRepository servicioRepository;

    public PublicServicioController(ServicioRepository servicioRepository) {
        this.servicioRepository = servicioRepository;
    }

    // Solo expone datos comerciales de servicios activos; no incluye códigos internos.
    @GetMapping
    public List<Map<String, Object>> list() {
        return servicioRepository.findByActivoTrueOrderByNombreAsc().stream()
                .map(servicio -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("id", servicio.getId());
                    item.put("name", servicio.getNombre());
                    item.put("description", servicio.getDescripcion());
                    item.put("basePrice", servicio.getPrecioBase());
                    item.put("estimatedMinutes", servicio.getDuracionEstimadaMinutos());
                    item.put("warrantyDays", servicio.getGarantiaDias());
                    item.put("category", servicio.getCategoriaServicio());
                    item.put("applianceTypeName", servicio.getCategoriaElectrodomestico() == null
                            ? null
                            : servicio.getCategoriaElectrodomestico().getNombre());
                    return item;
                })
                .toList();
    }
}
