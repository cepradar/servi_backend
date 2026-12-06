package com.inventory.service;

import com.inventory.dto.EnvaseFacturacionDto;
import com.inventory.model.EnvaseFacturacion;
import com.inventory.model.Sede;
import com.inventory.repository.EnvaseFacturacionRepository;
import com.inventory.repository.FacturaRepository;
import com.inventory.repository.SedeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class EnvaseFacturacionService {

    private final EnvaseFacturacionRepository repository;
    private final SedeRepository sedeRepository;
    private final FacturaRepository facturaRepository;

    public EnvaseFacturacionService(EnvaseFacturacionRepository repository,
                                    SedeRepository sedeRepository,
                                    FacturaRepository facturaRepository) {
        this.repository = repository;
        this.sedeRepository = sedeRepository;
        this.facturaRepository = facturaRepository;
    }

    @Transactional(readOnly = true)
    public List<EnvaseFacturacionDto> listar() {
        return repository.findAllByOrderByPredeterminadoDescNombreAsc().stream()
                .map(EnvaseFacturacionDto::from).toList();
    }

    @Transactional(readOnly = true)
    public EnvaseFacturacionDto obtener(Long id) {
        return EnvaseFacturacionDto.from(repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Envase facturador no encontrado.")));
    }

    @Transactional
    public EnvaseFacturacionDto guardar(Long id, EnvaseFacturacionDto dto) {
        validar(dto);
        EnvaseFacturacion envase = id == null ? new EnvaseFacturacion()
                : repository.findById(id).orElseThrow(
                    () -> new IllegalArgumentException("Envase facturador no encontrado."));
        String codigo = dto.codigo().trim().toUpperCase();
        if ((id == null && repository.findByCodigoIgnoreCase(codigo).isPresent())
                || (id != null && repository.existsByCodigoIgnoreCaseAndIdNot(codigo, id))) {
            throw new IllegalArgumentException("Ya existe un envase con el código " + codigo + ".");
        }
        if (dto.predeterminado()) {
            repository.findFirstByPredeterminadoTrueAndActivoTrue()
                    .filter(actual -> id == null || !actual.getId().equals(id))
                    .ifPresent(actual -> {
                        actual.setPredeterminado(false);
                        repository.save(actual);
                    });
        }
        copiar(envase, dto, codigo);
        return EnvaseFacturacionDto.from(repository.save(envase));
    }

    @Transactional
    public void eliminar(Long id) {
        EnvaseFacturacion envase = repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Envase facturador no encontrado."));
        if (sedeRepository.existsByEnvaseFacturacionId(id)) {
            throw new IllegalStateException("No se puede eliminar un envase asociado a una o más sedes.");
        }
        repository.delete(envase);
    }

    @Transactional(readOnly = true)
    public EnvaseFacturacion resolverParaSede(String codigoSede) {
        Sede sede = sedeRepository.findById(codigoSede == null ? "" : codigoSede.trim().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Sede no encontrada para facturación."));
        if (sede.getEnvaseFacturacion() == null) {
            throw new FacturacionDeshabilitadaException(
                    "La sede " + sede.getCodigoSede() + " no tiene habilitada la facturación electrónica.");
        }
        EnvaseFacturacion envase = sede.getEnvaseFacturacion();
        if (!envase.isActivo() || !envase.isHabilitado()) {
            throw new FacturacionDeshabilitadaException(
                    "La facturación electrónica no está habilitada para la sede " + sede.getCodigoSede() + ".");
        }
        validarConfiguracionDian(envase);
        return envase;
    }

    public long maximoFacturado(Long envaseId, String prefijo) {
        return facturaRepository.maxNumeroEnvase(envaseId, prefijo);
    }

    @Transactional(readOnly = true)
    public PoliticaFacturacion politicaParaSede(String codigoSede) {
        Sede sede = sedeRepository.findById(codigoSede == null ? "" : codigoSede.trim().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Sede no encontrada para facturación."));
        EnvaseFacturacion envase = sede.getEnvaseFacturacion();
        String responsabilidad = envase == null ? "R-99-PN" : envase.getResponsabilidadFiscal();
        return new PoliticaFacturacion("O-48".equals(responsabilidad), responsabilidad);
    }

    public record PoliticaFacturacion(boolean facturacionElectronicaObligatoria,
                                      String responsabilidadFiscal) {}

    private static void validar(EnvaseFacturacionDto dto) {
        if (dto.codigo() == null || dto.codigo().isBlank()) throw new IllegalArgumentException("El código es obligatorio.");
        if (dto.nombre() == null || dto.nombre().isBlank()) throw new IllegalArgumentException("El nombre es obligatorio.");
        if (dto.razonSocial() == null || dto.razonSocial().isBlank()) throw new IllegalArgumentException("La razón social es obligatoria.");
        if (dto.nit() == null || dto.nit().isBlank()) throw new IllegalArgumentException("El NIT es obligatorio.");
        if (dto.prefijo() == null || !dto.prefijo().matches("^[A-Z0-9]{1,10}$")) {
            throw new IllegalArgumentException("El prefijo debe tener entre 1 y 10 letras o números.");
        }
        if (dto.rangoDesde() <= 0 || dto.rangoHasta() < dto.rangoDesde()) {
            throw new IllegalArgumentException("El rango DIAN no es válido.");
        }
        if (dto.consecutivo() < dto.rangoDesde() - 1 || dto.consecutivo() > dto.rangoHasta()) {
            throw new IllegalArgumentException("El consecutivo debe estar entre el anterior al rango inicial y el rango final autorizado por la DIAN.");
        }
        if (dto.habilitado()) {
            validarConfiguracionDian(dto);
        }
    }

    private static void validarConfiguracionDian(EnvaseFacturacionDto dto) {
        if (dto.resolucionNumero() == null || dto.resolucionNumero().isBlank()) {
            throw new IllegalArgumentException("Debe registrar la resolución DIAN otorgada al envase.");
        }
        if (dto.resolucionFecha() == null) {
            throw new IllegalArgumentException("Debe registrar la fecha de la resolución DIAN.");
        }
        if (dto.vigenciaMeses() == null || dto.vigenciaMeses() <= 0) {
            throw new IllegalArgumentException("Debe registrar una vigencia DIAN válida.");
        }
        if (!"R-99-PN".equals(dto.responsabilidadFiscal())
                && !"O-48".equals(dto.responsabilidadFiscal())) {
            throw new IllegalArgumentException("La responsabilidad fiscal debe ser exactamente R-99-PN u O-48.");
        }
        if (dto.direccion() == null || dto.direccion().isBlank()
                || dto.ciudad() == null || dto.ciudad().isBlank()) {
            throw new IllegalArgumentException("Complete los datos fiscales del emisor antes de habilitar el envase.");
        }
        if (dto.vigenciaDesde() == null || dto.vigenciaHasta() == null
                || dto.vigenciaHasta().isBefore(dto.vigenciaDesde())) {
            throw new IllegalArgumentException("El rango de vigencia DIAN no es válido.");
        }
        if (dto.vigenciaHasta().isBefore(java.time.LocalDate.now())) {
            throw new IllegalArgumentException("La vigencia de la resolución DIAN está vencida.");
        }
        if (dto.claveTecnica() == null || dto.claveTecnica().isBlank()) {
            throw new IllegalArgumentException("Debe registrar la clave técnica DIAN del envase.");
        }
    }

    private static void validarConfiguracionDian(EnvaseFacturacion envase) {
        validarConfiguracionDian(EnvaseFacturacionDto.from(envase));
    }

    private static void copiar(EnvaseFacturacion e, EnvaseFacturacionDto dto, String codigo) {
        e.setCodigo(codigo);
        e.setNombre(dto.nombre().trim());
        e.setRazonSocial(dto.razonSocial().trim());
        e.setNit(dto.nit().trim());
        e.setDireccion(dto.direccion());
        e.setCiudad(dto.ciudad());
        e.setTelefono(dto.telefono());
        e.setCorreo(dto.correo());
        e.setResponsabilidadFiscal(dto.responsabilidadFiscal());
        e.setPrefijo(dto.prefijo().trim().toUpperCase());
        e.setConsecutivo(dto.consecutivo());
        e.setRangoDesde(dto.rangoDesde());
        e.setRangoHasta(dto.rangoHasta());
        e.setResolucionNumero(dto.resolucionNumero());
        e.setResolucionFecha(dto.resolucionFecha());
        e.setVigenciaDesde(dto.vigenciaDesde());
        e.setVigenciaHasta(dto.vigenciaHasta());
        e.setVigenciaMeses(dto.vigenciaMeses());
        e.setClaveTecnica(dto.claveTecnica());
        e.setAmbiente(dto.ambiente() == null ? EnvaseFacturacion.Ambiente.PRUEBAS
                : EnvaseFacturacion.Ambiente.valueOf(dto.ambiente().trim().toUpperCase()));
        e.setHabilitado(dto.habilitado());
        e.setActivo(dto.activo());
        e.setPredeterminado(dto.predeterminado());
    }
}
