package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.dto.FacturacionConfigDto;
import com.inventory.dto.FacturacionConfigRequest;
import com.inventory.model.ConfiguracionGlobal;
import com.inventory.model.EnvaseFacturacion;
import com.inventory.repository.ConfiguracionGlobalRepository;
import com.inventory.repository.EnvaseFacturacionRepository;
import com.inventory.repository.FacturaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.regex.Pattern;

/**
 * Parámetros de facturación (habilitada, prefijo, consecutivo) guardados en configuracion_global.
 * La fila del consecutivo se bloquea con SELECT ... FOR UPDATE, de modo que la asignación de números
 * se serializa entre transacciones y entre instancias; uk_factura_prefijo_numero es la red de seguridad final.
 */
@Service
public class FacturacionConfigService {

    static final String CLAVE_HABILITADA = "facturacion.habilitada";
    static final String CLAVE_PREFIJO = "facturacion.prefijo";
    static final String CLAVE_CONSECUTIVO = "facturacion.consecutivo";

    private static final Pattern PREFIJO_VALIDO = Pattern.compile("^[A-Z0-9]{1,10}$");
    private static final long CONSECUTIVO_MAXIMO = 999_999_999L;

    private final ConfiguracionGlobalRepository configRepository;
    private final FacturaRepository facturaRepository;
    private final EnvaseFacturacionRepository envaseRepository;
    private final EnvaseFacturacionService envaseService;
    private final DianProperties dian;

    public FacturacionConfigService(ConfiguracionGlobalRepository configRepository,
                                    FacturaRepository facturaRepository,
                                    EnvaseFacturacionRepository envaseRepository,
                                    EnvaseFacturacionService envaseService,
                                    DianProperties dian) {
        this.configRepository = configRepository;
        this.facturaRepository = facturaRepository;
        this.envaseRepository = envaseRepository;
        this.envaseService = envaseService;
        this.dian = dian;
    }

    /** Número asignado a una factura nueva. */
    public record NumeroFactura(String prefijo, long numero) {
        public String formato() {
            return prefijo + "-" + String.format("%06d", numero);
        }
    }

    public record ReservaFactura(NumeroFactura numero, EnvaseFacturacion envase) {
    }

    @Transactional
    public boolean estaHabilitada() {
        asegurarParametros();
        return leerHabilitada();
    }

    @Transactional
    public FacturacionConfigDto obtener() {
        asegurarParametros();
        return construirDto();
    }

    @Transactional
    public FacturacionConfigDto actualizar(FacturacionConfigRequest req, String usuario) {
        asegurarParametros();
        ConfiguracionGlobal consecutivoRow = bloquearConsecutivo();

        String prefijo = req.prefijo() == null ? prefijoActual() : normalizarPrefijo(req.prefijo());
        long maxReal = facturaRepository.maxNumero(prefijo);
        long actual = Math.max(Long.parseLong(consecutivoRow.getValor()), maxReal);
        long nuevo = req.consecutivo() == null ? actual : req.consecutivo();

        if (nuevo < 0 || nuevo > CONSECUTIVO_MAXIMO) {
            throw new IllegalArgumentException("El consecutivo debe estar entre 0 y " + CONSECUTIVO_MAXIMO + ".");
        }
        if (nuevo < maxReal) {
            throw new IllegalArgumentException("El consecutivo no puede ser menor que " + maxReal
                    + ", último número ya utilizado con el prefijo " + prefijo + ".");
        }

        if (req.habilitada() != null) guardar(CLAVE_HABILITADA, String.valueOf(req.habilitada()), usuario);
        guardar(CLAVE_PREFIJO, prefijo, usuario);
        consecutivoRow.setValor(String.valueOf(nuevo));
        consecutivoRow.setModificadoPor(usuario);
        configRepository.save(consecutivoRow);
        return construirDto();
    }

    /** Reserva el siguiente número del rango DIAN del envase asignado explícitamente a la sede. */
    @Transactional(propagation = Propagation.MANDATORY)
    public ReservaFactura reservarSiguienteDian(String codigoSede) {
        EnvaseFacturacion resolved = envaseService.resolverParaSede(codigoSede);
        EnvaseFacturacion envase = envaseRepository.findByIdForUpdate(resolved.getId())
                .orElseThrow(() -> new IllegalStateException("El envase facturador ya no existe."));
        if (!envase.isActivo() || !envase.isHabilitado()) {
            throw new FacturacionDeshabilitadaException(
                    "La facturación electrónica no está habilitada para esta sede.");
        }
        if (envase.getResolucionFecha() != null && envase.getVigenciaMeses() != null
                && java.time.LocalDate.now().isAfter(envase.getResolucionFecha().plusMonths(envase.getVigenciaMeses()))) {
            throw new FacturacionDeshabilitadaException(
                    "La resolución DIAN del envase está vencida para esta sede.");
        }
        long base = Math.max(envase.getConsecutivo(),
                facturaRepository.maxNumeroEnvase(envase.getId(), envase.getPrefijo()));
        long numero = Math.max(base + 1, envase.getRangoDesde());
        if (numero > envase.getRangoHasta()) {
            throw new IllegalStateException("Rango de numeración agotado para el envase " + envase.getNombre());
        }
        envase.setConsecutivo(numero);
        envaseRepository.save(envase);
        return new ReservaFactura(new NumeroFactura(envase.getPrefijo(), numero), envase);
    }

    // ── Internos ─────────────────────────────────────────────────────────────

    private FacturacionConfigDto construirDto() {
        String prefijo = prefijoActual();
        long minimo = facturaRepository.maxNumero(prefijo);
        long ultimo = Math.max(Long.parseLong(leer(CLAVE_CONSECUTIVO).orElseThrow()), minimo);
        long proximo = Math.max(ultimo + 1, dian.getRangoDesde());
        return new FacturacionConfigDto(
                leerHabilitada(),
                prefijo, ultimo, minimo, proximo,
                new NumeroFactura(prefijo, proximo).formato(),
                dian.getRangoDesde(), dian.getRangoHasta());
    }

    private String normalizarPrefijo(String raw) {
        String prefijo = raw.trim().toUpperCase();
        if (prefijo.isEmpty()) {
            throw new IllegalArgumentException("El prefijo es obligatorio.");
        }
        if (!PREFIJO_VALIDO.matcher(prefijo).matches()) {
            throw new IllegalArgumentException(
                    "El prefijo solo admite letras y números, sin espacios, hasta 10 caracteres.");
        }
        return prefijo;
    }

    private String prefijoActual() {
        return leer(CLAVE_PREFIJO).orElse(dian.getPrefijo());
    }

    private boolean leerHabilitada() {
        return leer(CLAVE_HABILITADA).map(Boolean::parseBoolean).orElse(true);
    }

    private java.util.Optional<String> leer(String clave) {
        return configRepository.findValorByClave(clave);
    }

    private ConfiguracionGlobal bloquearConsecutivo() {
        return configRepository.findByClaveForUpdate(CLAVE_CONSECUTIVO).orElseThrow();
    }

    private void guardar(String clave, String valor, String usuario) {
        ConfiguracionGlobal c = configRepository.findById(clave).orElseThrow();
        c.setValor(valor);
        c.setModificadoPor(usuario);
        configRepository.save(c);
    }

    /** Siembra los parámetros con los valores actuales del sistema si aún no existen. */
    private void asegurarParametros() {
        configRepository.insertarSiNoExiste(CLAVE_HABILITADA, "true", "Facturación habilitada");
        configRepository.insertarSiNoExiste(CLAVE_PREFIJO, dian.getPrefijo(), "Prefijo de las facturas nuevas");
        configRepository.insertarSiNoExiste(CLAVE_CONSECUTIVO,
                String.valueOf(facturaRepository.maxNumero(dian.getPrefijo())),
                "Último consecutivo de factura utilizado");
    }
}
