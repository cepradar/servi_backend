package com.inventory.dto;

import com.inventory.model.EnvaseFacturacion;

import java.time.LocalDate;

public record EnvaseFacturacionDto(
        Long id,
        String codigo,
        String nombre,
        String razonSocial,
        String nit,
        String direccion,
        String ciudad,
        String telefono,
        String correo,
        String responsabilidadFiscal,
        String prefijo,
        long consecutivo,
        long rangoDesde,
        long rangoHasta,
        String resolucionNumero,
        LocalDate resolucionFecha,
        LocalDate vigenciaDesde,
        LocalDate vigenciaHasta,
        Integer vigenciaMeses,
        String claveTecnica,
        String ambiente,
        boolean habilitado,
        boolean activo,
        boolean predeterminado,
        long proximoNumero,
        String proximaFactura) {

    public static EnvaseFacturacionDto from(EnvaseFacturacion envase) {
        long proximo = Math.max(envase.getConsecutivo() + 1, envase.getRangoDesde());
        return new EnvaseFacturacionDto(
                envase.getId(), envase.getCodigo(), envase.getNombre(), envase.getRazonSocial(),
                envase.getNit(), envase.getDireccion(), envase.getCiudad(), envase.getTelefono(),
                envase.getCorreo(), envase.getResponsabilidadFiscal(), envase.getPrefijo(),
                envase.getConsecutivo(), envase.getRangoDesde(), envase.getRangoHasta(),
                envase.getResolucionNumero(), envase.getResolucionFecha(), envase.getVigenciaDesde(),
                envase.getVigenciaHasta(), envase.getVigenciaMeses(), envase.getClaveTecnica(),
                envase.getAmbiente().name(), envase.isHabilitado(), envase.isActivo(),
                envase.isPredeterminado(), proximo,
                envase.getPrefijo() + "-" + String.format("%06d", proximo));
    }
}
