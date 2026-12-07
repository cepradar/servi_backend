package com.inventory.service;

import com.inventory.config.DianProperties;
import com.inventory.dto.CompanyDto;
import com.inventory.dto.OrdenDeServicioDto;
import com.inventory.dto.VentaDetalleDto;
import com.inventory.dto.VentaDto;
import com.inventory.model.*;
import com.inventory.repository.ReportTemplateRepository;
import net.sf.jasperreports.engine.JREmptyDataSource;
import net.sf.jasperreports.engine.JRException;
import net.sf.jasperreports.engine.JasperReport;
import net.sf.jasperreports.engine.data.JRBeanCollectionDataSource;
import net.sf.jasperreports.engine.data.JRMapCollectionDataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Servicio facade para generación de documentos (PDF) del sistema.
 *
 * Arquitectura de resolución de plantilla:
 * <ol>
 *   <li>Busca plantilla activa en BD por módulo + tipoDocumento</li>
 *   <li>Si no hay ninguna en BD, usa la plantilla del sistema (classpath /reports/)</li>
 * </ol>
 *
 * Los módulos (Ventas, Órdenes, etc.) solo deben llamar a este servicio.
 * Ningún módulo necesita conocer JasperReports directamente.
 */
@Service
@Transactional
public class DocumentoGeneradorService {

    private static final Logger log = LoggerFactory.getLogger(DocumentoGeneradorService.class);

    private final JasperReportService jasperService;
    private final ReportTemplateRepository templateRepository;
    private final ReportStorageService storageService;
    private final VentasService ventasService;
    private final OrdenDeServicioService ordenService;
    private final CompanyService companyService;
    private final FacturacionElectronicaService facturacionService;
    private final DianProperties dian;

    public DocumentoGeneradorService(JasperReportService jasperService,
                                     ReportTemplateRepository templateRepository,
                                     ReportStorageService storageService,
                                     VentasService ventasService,
                                     OrdenDeServicioService ordenService,
                                     CompanyService companyService,
                                     FacturacionElectronicaService facturacionService,
                                     DianProperties dian) {
        this.jasperService = jasperService;
        this.templateRepository = templateRepository;
        this.storageService = storageService;
        this.ventasService = ventasService;
        this.ordenService = ordenService;
        this.companyService = companyService;
        this.facturacionService = facturacionService;
        this.dian = dian;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // API PÚBLICA — llamada desde controllers
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Genera el PDF de factura para una venta.
     *
     * @param ventaId ID de la venta
     * @return bytes del PDF
     */
    public byte[] generarFactura(String ventaId) throws Exception {
        // Consultar una FE existente nunca debe consumir numeración DIAN.
        Optional<Factura> fe = facturacionService.buscarPorVenta(ventaId);
        if (fe.isPresent()) return generarFacturaElectronica(fe.get());

        return generarDocumentoVenta(ventaId);
    }

    /** Genera el reporte operativo base de una venta, sin sustituirlo por la FE. */
    public byte[] generarDocumentoVenta(String ventaId) throws Exception {
        VentaDto venta = ventasService.obtenerVentaPorId(ventaId);
        Map<String, String> empresa = buildEmpresaMap();

        JasperReport report = resolverPlantilla(
                ReportTemplate.ModuloReporte.VENTAS,
                ReportTemplate.TipoDocumento.FACTURA_VENTA);

        Map<String, Object> params = buildFacturaParams(venta, empresa);
        List<VentaDetalleDto> detalles = venta.getDetalles() != null
                ? venta.getDetalles()
                : Collections.emptyList();

        JRBeanCollectionDataSource dataSource = new JRBeanCollectionDataSource(detalles);
        try {
            return jasperService.exportToPdf(report, params, dataSource);
        } catch (JRException configuredTemplateFailure) {
            JasperReport systemReport = jasperService.getSystemTemplate("factura");
            if (report == systemReport) {
                throw configuredTemplateFailure;
            }
            log.warn("La plantilla configurada falló al generar la venta {}; se usará la plantilla del sistema: {}",
                    ventaId, configuredTemplateFailure.getMessage());
            return jasperService.exportToPdf(systemReport, params, new JRBeanCollectionDataSource(detalles));
        }
    }

    /**
     * Genera el PDF de orden de servicio.
     *
     * @param ordenId ID de la orden de servicio
     * @return bytes del PDF
     */
    public byte[] generarOrdenServicio(String ordenId) throws Exception {
        OrdenDeServicioDto orden = ordenService.obtenerServicioPorId(ordenId);
        Map<String, String> empresa = buildEmpresaMap();

        JasperReport report = resolverPlantilla(
                ReportTemplate.ModuloReporte.ORDENES,
                ReportTemplate.TipoDocumento.ORDEN_SERVICIO);

        List<VentaDto> ventas = Collections.emptyList();
        try {
            if (orden.getId() != null) ventas = ventasService.obtenerVentasPorOrden(orden.getId());
        } catch (Exception e) {
            log.warn("No se pudieron obtener ventas asociadas a la orden {}: {}", ordenId, e.getMessage());
        }
        Map<String, Object> params = buildOrdenParams(orden, empresa, ventas);
        List<Map<String, ?>> filas = new ArrayList<>(JasperReportService.crearFilasServiciosOrden(orden.getDetalles()));
        int numeroFila = filas.size() + 1;
        for (VentaDto venta : ventas) {
            if (venta == null || !venta.isActivo()) continue;
            if (venta.getDetalles() == null) continue;
            for (VentaDetalleDto producto : venta.getDetalles()) {
                if (producto == null || (producto.getTipoItem() != null
                        && !"PRODUCTO".equalsIgnoreCase(producto.getTipoItem()))) continue;
                if ((producto.getProductNombre() == null || producto.getProductNombre().isBlank())
                        && (producto.getProductId() == null || producto.getProductId().isBlank())) continue;
                filas.add(JasperReportService.crearFilaOrden(numeroFila++, "Producto", producto.getProductId(),
                        producto.getProductNombre(), producto.getCantidad(), producto.getPrecioUnitario(),
                        producto.getSubtotal(), null, null));
            }
        }
        params.put("TOTAL_COSTO", formatMonto(calcularTotalOrdenConVentas(orden, ventas)));
        log.debug("Generando PDF de orden {}", ordenId);
        try {
            return jasperService.exportToPdf(report, params, new JRMapCollectionDataSource(filas));
        } catch (JRException configuredTemplateFailure) {
            JasperReport systemReport = jasperService.getSystemTemplate("orden_servicio");
            if (report == systemReport) {
                throw configuredTemplateFailure;
            }
            log.warn("La plantilla configurada falló al generar la orden {}; se usará la plantilla del sistema: {}",
                    ordenId, configuredTemplateFailure.getMessage());
            return jasperService.exportToPdf(systemReport, params, new JRMapCollectionDataSource(filas));
        }
    }

    /**
     * PDF de entrega: UNA sola Factura Electrónica de Venta con la mano de obra de la orden
     * y los repuestos de sus ventas asociadas. La emite si aún no existe.
     */
    public byte[] generarPdfEntrega(String ordenId) throws Exception {
        Optional<Factura> factura = facturacionService.buscarPorOrden(ordenId);
        if (factura.isPresent()) return generarFacturaElectronica(factura.get());
        return generarOrdenServicio(ordenId);
    }

    /** Renderiza la plantilla factura_electronica.jrxml a partir de la factura persistida y sus orígenes. */
    public byte[] generarFacturaElectronica(Factura factura) throws Exception {
        FacturacionElectronicaService.FacturaContexto ctx = facturacionService.cargarContexto(factura);
        JasperReport report = resolverPlantilla(
            ReportTemplate.ModuloReporte.VENTAS,
            ReportTemplate.TipoDocumento.FACTURA_ELECTRONICA);
        Map<String, Object> params = buildFacturaElectronicaParams(ctx);
        try {
            return jasperService.exportToPdf(report, params, new JRBeanCollectionDataSource(ctx.getItems()));
        } catch (JRException configuredTemplateFailure) {
            JasperReport bundledReport = jasperService.getSystemTemplate("factura_electronica");
            if (report == bundledReport) throw configuredTemplateFailure;
            log.warn("La plantilla configurada de factura electrónica falló; se usará la plantilla empaquetada: {}",
                configuredTemplateFailure.getMessage());
            return jasperService.exportToPdf(bundledReport, params,
                new JRBeanCollectionDataSource(ctx.getItems()));
        }
    }

    private Map<String, Object> buildFacturaElectronicaParams(FacturacionElectronicaService.FacturaContexto ctx) {
        Factura f = ctx.getFactura();
        OrdenDeServicio orden = ctx.getOrden();
        Cliente cliente = ctx.getCliente();
        Map<String, Object> p = new HashMap<>();

        // Emisor: usar instantánea del envase; fallback solo para documentos históricos previos a V16.
        Optional<CompanyDto> company = companyService.getCompanyInfo();
        p.put("EMPRESA_NOMBRE", nvl(f.getEmisorRazonSocial(), company.map(c -> nvl(c.getRazonSocial())).orElse("Mi Empresa")));
        p.put("EMPRESA_NIT", nvl(f.getEmisorNit(), company.map(c -> nvl(c.getNit())).orElse("")));
        p.put("EMPRESA_RESPONSABILIDAD", nvl(f.getEmisorResponsabilidadFiscal(), company.map(c -> c.getNumeroRegimen())
                .filter(s -> s != null && !s.isBlank()).orElse(dian.getResponsabilidad())));
        p.put("EMPRESA_DIRECCION", nvl(f.getEmisorDireccion(), company.map(c -> nvl(c.getDireccion())).orElse("")));
        p.put("EMPRESA_CIUDAD", nvl(f.getEmisorCiudad(), company.map(c -> nvl(c.getCiudad())).orElse("")));
        p.put("EMPRESA_TELEFONO", nvl(f.getEmisorTelefono(), company.map(c -> nvl(c.getTelefono())).orElse("")));
        p.put("EMPRESA_EMAIL", nvl(f.getEmisorCorreo(), company.map(c -> nvl(c.getCorreo())).orElse("")));
        company.flatMap(c -> c.getId() != null ? companyService.getCompanyLogo(c.getId()) : Optional.<byte[]>empty())
                .filter(b -> b.length > 0)
                .ifPresent(b -> p.put("LOGO", new java.io.ByteArrayInputStream(b)));

        // Factura, resolución, CUFE y QR
        java.time.format.DateTimeFormatter fechaHora = java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
        p.put("FE_CONSECUTIVO", f.getConsecutivoDian());
        p.put("RES_NUMERO", f.getResolucionNumero());
        p.put("RES_FECHA", f.getResolucionFecha() != null ? f.getResolucionFecha().toString() : dian.getResolucionFecha());
        p.put("RES_RANGO_DESDE", f.getPrefijo() + "-" + (f.getRangoDesde() != null ? f.getRangoDesde() : dian.getRangoDesde()));
        p.put("RES_RANGO_HASTA", f.getPrefijo() + "-" + (f.getRangoHasta() != null ? f.getRangoHasta() : dian.getRangoHasta()));
        p.put("RES_VIGENCIA_MESES", String.valueOf(f.getVigenciaMeses() != null ? f.getVigenciaMeses() : dian.getVigenciaMeses()));
        p.put("CUFE", nvl(f.getCufe()));
        p.put("QR_IMAGE", generarQr(nvl(f.getQrCode())));

        // Origen
        p.put("TIPO_ORIGEN", f.getTipoOrigen());
        p.put("ORIGEN_ID", f.getOrigenId());
        p.put("VENTAS_ASOCIADAS", ctx.getVentas().stream().map(Venta::getId)
                .filter(id -> !id.equals(f.getOrigenId())).collect(Collectors.joining(", ")));

        // Adquirente
        if (cliente != null) {
            p.put("CLIENTE_NOMBRE", (nvl(cliente.getNombre()) + " " + nvl(cliente.getApellido())).trim());
            p.put("CLIENTE_TIPO_DOC", cliente.getTipoDocumento() != null ? nvl(cliente.getTipoDocumento().getName()) : "Doc.");
            p.put("CLIENTE_DOCUMENTO", nvl(cliente.getNit()));
            p.put("CLIENTE_TELEFONO", nvl(cliente.getTelefono()));
            p.put("CLIENTE_EMAIL", nvl(cliente.getEmail()));
            p.put("CLIENTE_DIRECCION", nvl(cliente.getDireccion()));
        }

        // Fechas y pago
        p.put("FECHA_EXPEDICION", f.getFechaExpedicion().format(fechaHora));
        p.put("FECHA_VENCIMIENTO", f.getFechaVencimiento() != null
                ? f.getFechaVencimiento().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "");
        p.put("FORMA_PAGO", capitalizar(f.getFormaPago()));
        p.put("MEDIO_PAGO", capitalizar(f.getMedioPago()));

        // Taller (solo si hay orden)
        if (orden != null) {
            ClienteElectrodomestico eq = orden.getClienteElectrodomestico();
            if (eq != null) {
                p.put("EQUIPO_MARCA", eq.getMarcaElectrodomestico() != null ? nvl(eq.getMarcaElectrodomestico().getNombre()) : "");
                p.put("EQUIPO_MODELO", nvl(eq.getElectrodomesticoModelo()));
                p.put("EQUIPO_SERIE", nvl(eq.getNumeroSerie()));
            }
            p.put("DIAGNOSTICO", unir(orden.getDetalle(), true, orden.getDiagnostico()));
            p.put("SOLUCION", unir(orden.getDetalle(), false, orden.getSolucion()));
            p.put("OBSERVACIONES", nvl(orden.getObservaciones()));
            p.put("GARANTIA", orden.getGarantiaServicio() != null
                    ? "Garantía de " + orden.getGarantiaServicio() + " días sobre la mano de obra y repuestos instalados. "
                      + "No cubre daños por mal uso, humedad, golpes o manipulación por terceros."
                    : "");
        } else {
            p.put("OBSERVACIONES", ctx.getVentas().stream().map(Venta::getObservaciones)
                    .filter(o -> o != null && !o.isBlank()).collect(Collectors.joining(" ")));
            p.put("GARANTIA", "Garantía legal de los productos según la Ley 1480 de 2011 (Estatuto del Consumidor).");
        }

        // Totales (BigDecimal: el reporte los formatea como $ 25.000,00)
        BigDecimal base0 = BigDecimal.ZERO;
        BigDecimal baseGravada = BigDecimal.ZERO;
        for (FacturacionElectronicaService.FacturaItem it : ctx.getItems()) {
            BigDecimal ivaLinea = FacturacionElectronicaService.ivaIncluido(it);
            if (ivaLinea.signum() == 0) {
                base0 = base0.add(it.getTotal());
            } else {
                baseGravada = baseGravada.add(it.getTotal().subtract(ivaLinea));
            }
        }
        p.put("SUBTOTAL", f.getSubtotal());
        p.put("DESCUENTOS", f.getDescuentos());
        p.put("BASE_IVA_0", base0.setScale(2, RoundingMode.HALF_UP));
        p.put("BASE_IVA_19", baseGravada.setScale(2, RoundingMode.HALF_UP));
        p.put("IVA_19", f.getIva());
        p.put("IMPOCONSUMO", BigDecimal.ZERO);
        p.put("TOTAL_PAGAR", f.getTotal());
        p.put("TOTAL_LETRAS", NumeroALetras.pesos(f.getTotal()));
        return p;
    }

    private java.awt.Image generarQr(String contenido) {
        if (contenido.isBlank()) return null;
        try {
            com.google.zxing.common.BitMatrix m = new com.google.zxing.qrcode.QRCodeWriter()
                    .encode(contenido, com.google.zxing.BarcodeFormat.QR_CODE, 220, 220);
            int n = m.getWidth();
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(n, n, java.awt.image.BufferedImage.TYPE_INT_RGB);
            for (int x = 0; x < n; x++)
                for (int y = 0; y < n; y++)
                    img.setRGB(x, y, m.get(x, y) ? 0x000000 : 0xFFFFFF);
            return img;
        } catch (Exception | LinkageError e) {
            log.warn("No se pudo generar el QR: {}", e.getMessage());
            return null;
        }
    }

    private String unir(List<OrdenDeServicioDetalle> detalles, boolean diagnostico, String respaldo) {
        String texto = detalles == null ? "" : detalles.stream()
                .map(d -> diagnostico ? d.getObservaciones() : d.getCierreTecnico())
                .filter(s -> s != null && !s.isBlank()).map(String::trim)
                .collect(Collectors.joining("; "));
        return !texto.isEmpty() ? texto : nvl(trim(respaldo));
    }

    private String capitalizar(String s) {
        if (s == null || s.isBlank()) return "";
        String l = s.toLowerCase(java.util.Locale.ROOT);
        return Character.toUpperCase(l.charAt(0)) + l.substring(1);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // RESOLUCIÓN DE PLANTILLA
    // ═══════════════════════════════════════════════════════════════════════════

    /**
     * Resuelve la plantilla Jasper a usar:
     * 1. Busca en BD la plantilla activa del módulo/tipoDocumento con JASPER compilado
     * 2. Si no, busca en BD con JRXML (compila al vuelo)
     * 3. Si no, usa la del classpath (sistema)
     */
    private JasperReport resolverPlantilla(ReportTemplate.ModuloReporte modulo,
                                            ReportTemplate.TipoDocumento tipoDocumento) throws Exception {

        Optional<ReportTemplate> opt = templateRepository
                .findByModuloAndTipoDocumentoAndActivoTrue(modulo, tipoDocumento);

        if (opt.isPresent()) {
            ReportTemplate tpl = opt.get();
            log.info("Usando plantilla BD: {} (modulo={}, tipo={})", tpl.getNombre(), modulo, tipoDocumento);

            // Preferir .jasper compilado (más rápido)
            if (tpl.getArchivoJasperNombre() != null) {
                try {
                    byte[] jasperBytes = storageService.readFile(tpl.getArchivoJasperNombre());
                    return (JasperReport) net.sf.jasperreports.engine.util.JRLoader
                            .loadObject(new java.io.ByteArrayInputStream(jasperBytes));
                } catch (Exception e) {
                    log.warn("No se pudo cargar .jasper de BD, intentando .jrxml: {}", e.getMessage());
                }
            }

            // Fallback a .jrxml
            if (tpl.getArchivoJrxmlNombre() != null) {
                try {
                    byte[] jrxmlBytes = storageService.readFile(tpl.getArchivoJrxmlNombre());
                    return jasperService.compileJrxml(jrxmlBytes);
                } catch (Exception e) {
                    log.warn("No se pudo compilar .jrxml de BD, usando plantilla del sistema: {}", e.getMessage());
                }
            }
        }

        // Plantilla del sistema (classpath)
        String templateName = tipoDocumento.getTemplateName();
        log.info("Usando plantilla del sistema: {}.jrxml (modulo={}, tipo={})", templateName, modulo, tipoDocumento);
        return jasperService.getSystemTemplate(templateName);
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // CONSTRUCCIÓN DE PARÁMETROS
    // ═══════════════════════════════════════════════════════════════════════════

    private Map<String, String> buildEmpresaMap() {
        Map<String, String> empresa = new HashMap<>();
        companyService.getCompanyInfo().ifPresent(c -> {
            empresa.put("nombre", nvl(c.getRazonSocial()));
            empresa.put("nit", nvl(c.getNit()));
            empresa.put("direccion", nvl(c.getDireccion()));
            empresa.put("telefono", nvl(c.getTelefono()));
            empresa.put("email", nvl(c.getCorreo()));
        });
        return empresa;
    }

    private Map<String, Object> buildFacturaParams(VentaDto venta, Map<String, String> empresa) {
        Map<String, Object> p = new HashMap<>();
        // Empresa
        p.put("EMPRESA_NOMBRE",    safeGet(empresa, "nombre", "Mi Empresa"));
        p.put("EMPRESA_NIT",       safeGet(empresa, "nit", ""));
        p.put("EMPRESA_DIRECCION", safeGet(empresa, "direccion", ""));
        p.put("EMPRESA_TELEFONO",  safeGet(empresa, "telefono", ""));
        p.put("EMPRESA_EMAIL",     safeGet(empresa, "email", ""));
        // Venta
        p.put("VENTA_ID",           venta.getId() != null ? venta.getId().toString() : "");
        p.put("VENTA_FECHA",        venta.getFecha() != null
                ? venta.getFecha().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) : "");
        p.put("VENTA_TOTAL",        formatMonto(venta.getTotalVenta()));
        p.put("VENTA_OBSERVACIONES", nvl(venta.getObservaciones()));
        // Cliente
        p.put("CLIENTE_NOMBRE",     nvl(venta.getNombreComprador()));
        p.put("CLIENTE_DOCUMENTO",  nvl(venta.getClienteId()));
        p.put("CLIENTE_TELEFONO",   nvl(venta.getTelefonoComprador()));
        p.put("CLIENTE_EMAIL",      nvl(venta.getEmailComprador()));
        // Vendedor
        p.put("VENDEDOR_NOMBRE",    nvl(venta.getUsuarioNombre()));
        return p;
    }

    private Map<String, Object> buildOrdenParams(OrdenDeServicioDto orden, Map<String, String> empresa,
                                                  List<VentaDto> ventas) {
        Map<String, Object> p = new HashMap<>();
        // Empresa
        p.put("EMPRESA_NOMBRE",    safeGet(empresa, "nombre", "Mi Empresa"));
        p.put("EMPRESA_NIT",       safeGet(empresa, "nit", ""));
        p.put("EMPRESA_DIRECCION", safeGet(empresa, "direccion", ""));
        p.put("EMPRESA_TELEFONO",  safeGet(empresa, "telefono", ""));
        p.put("EMPRESA_EMAIL",     safeGet(empresa, "email", ""));
        // Orden
        p.put("ORDEN_ID",          nvl(orden.getId()));
        p.put("ORDEN_ESTADO",      estadoOrdenParaReporte(orden));
        p.put("ORDEN_FECHA_INGRESO", orden.getFechaIngreso() != null
                ? orden.getFechaIngreso().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) : "");
        p.put("ORDEN_FECHA_SALIDA", orden.getFechaSalida() != null
                ? orden.getFechaSalida().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) : "Pendiente");
        p.put("ORDEN_GARANTIA",     orden.getGarantiaServicio() != null
                ? orden.getGarantiaServicio() + " días" : "");
        // Cliente
        p.put("CLIENTE_NOMBRE",     (nvl(orden.getClienteNombre()) + " " + nvl(orden.getClienteApellido())).trim());
        p.put("CLIENTE_DOCUMENTO",  nvl(orden.getClienteId()));
        p.put("CLIENTE_TELEFONO",   nvl(orden.getClienteTelefono()));
        p.put("CLIENTE_EMAIL",      nvl(orden.getClienteEmail()));
        // Equipo
        p.put("EQUIPO_TIPO",        nvl(orden.getElectrodomesticoTipo()));
        p.put("EQUIPO_MARCA",       nvl(orden.getElectrodomesticoMarca()));
        p.put("EQUIPO_MODELO",      nvl(orden.getElectrodomesticoModelo()));
        p.put("EQUIPO_SERIE",       "");
        // Servicio
        p.put("TIPO_SERVICIO",         nvl(orden.getTipoServicio()));
        p.put("DESCRIPCION_PROBLEMA",  nvl(trim(orden.getDescripcionProblema())));

        // Construir DIAGNOSTICO a partir de los detalles (observaciones) si existen,
        // si no, usar el campo a nivel de orden.
        String diagFromDetails = null;
        if (orden.getDetalles() != null && !orden.getDetalles().isEmpty()) {
            StringBuilder sb = new StringBuilder();
            orden.getDetalles().forEach(d -> {
                if (d != null && d.getObservaciones() != null && !d.getObservaciones().isBlank()) {
                    if (sb.length() > 0) sb.append("\n");
                    sb.append(d.getObservaciones().trim());
                }
            });
            diagFromDetails = sb.length() > 0 ? sb.toString() : null;
        }
        String diagnosticoFinal = diagFromDetails != null ? diagFromDetails : trim(orden.getDiagnostico());
        p.put("DIAGNOSTICO", nvl(diagnosticoFinal));

        // Construir SOLUCION a partir de los detalles (cierreTecnico) si existen,
        // si no, usar el campo a nivel de orden.
        String solFromDetails = null;
        if (orden.getDetalles() != null && !orden.getDetalles().isEmpty()) {
            StringBuilder sb2 = new StringBuilder();
            orden.getDetalles().forEach(d -> {
                if (d != null && d.getCierreTecnico() != null && !d.getCierreTecnico().isBlank()) {
                    if (sb2.length() > 0) sb2.append("\n");
                    sb2.append(d.getCierreTecnico().trim());
                }
            });
            solFromDetails = sb2.length() > 0 ? sb2.toString() : null;
        }
        String solucionFinal = solFromDetails != null ? solFromDetails : trim(orden.getSolucion());
        p.put("SOLUCION", nvl(solucionFinal));

        // Si existen ventas relacionadas con la orden, usar los nombres de productos
        // en los detalles de venta como 'partes cambiadas'. Si no, usar el campo de la orden.
        java.util.Set<String> nombresPartes = new java.util.LinkedHashSet<>();
        for (VentaDto venta : ventas) {
            if (venta == null || !venta.isActivo() || venta.getDetalles() == null) continue;
            for (VentaDetalleDto detalle : venta.getDetalles()) {
                if (detalle != null && detalle.getProductNombre() != null && !detalle.getProductNombre().isBlank()) {
                    nombresPartes.add(detalle.getProductNombre().trim());
                }
            }
        }
        p.put("PARTES_CAMBIADAS",      nvl(!nombresPartes.isEmpty()
                ? String.join(", ", nombresPartes) : trim(orden.getPartesCambiadas())));
        p.put("COSTO_SERVICIO",        formatMonto(orden.getCostoServicio()));
        p.put("TOTAL_COSTO",           formatMonto(orden.getTotalCosto()));
        p.put("OBSERVACIONES",         nvl(orden.getObservaciones()));
        // Personal
        p.put("TECNICO_NOMBRE",        nvl(orden.getTecnicoAsignadoNombre()));
        p.put("RECEPCIONISTA_NOMBRE",  nvl(orden.getUsuarioNombre()));
        return p;
    }

    static BigDecimal calcularTotalOrdenConVentas(OrdenDeServicioDto orden, List<VentaDto> ventas) {
        BigDecimal total = orden != null && orden.getTotalCosto() != null
                ? orden.getTotalCosto() : BigDecimal.ZERO;
        if (ventas == null) return total;

        for (VentaDto venta : ventas) {
            if (venta == null || !venta.isActivo()) continue;
            if (venta.getTotalVenta() != null) {
                total = total.add(venta.getTotalVenta());
                continue;
            }
            if (venta.getDetalles() == null) continue;
            for (VentaDetalleDto detalle : venta.getDetalles()) {
                if (detalle != null && (detalle.getTipoItem() == null
                        || "PRODUCTO".equalsIgnoreCase(detalle.getTipoItem()))
                        && detalle.getSubtotal() != null) {
                    total = total.add(detalle.getSubtotal());
                }
            }
        }
        return total;
    }

    private String estadoOrdenParaReporte(OrdenDeServicioDto orden) {
        String estado = nvl(orden.getEstado()).trim().toUpperCase(java.util.Locale.ROOT);
        String estadoFacturacion = nvl(orden.getEstadoFacturacion()).trim().toUpperCase(java.util.Locale.ROOT);

        if ("FACTURADA_FE".equals(estadoFacturacion)) {
            return "CERRADA - FACTURADA";
        }
        if (orden.isEntregado() && orden.isPagoConfirmado()) {
            return "CERRADA - PAGADA";
        }
        if (orden.isEntregado() || "ENTREGADO".equals(estado)
                || "ORDEN_SERVICIO_ENTREGADA".equals(estado)) {
            return "CERRADA";
        }
        if ("ORDEN_SERVICIO_CANCELADA".equals(estado) || "CANCELADO".equals(estado)) {
            return "CANCELADA";
        }
        if ("ORDEN_SERVICIO_CREADA".equals(estado) || "CREADA".equals(estado)
                || "RECIBIDO".equals(estado)) {
            return "CREADA";
        }
        return "EN PROCESO";
    }

    private String trim(String s) {
        return s != null ? s.trim() : null;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // UTILIDADES INTERNAS
    // ═══════════════════════════════════════════════════════════════════════════

    private String nvl(String s) {
        return s != null ? s : "";
    }

    private String nvl(String preferred, String fallback) {
        return preferred != null && !preferred.isBlank() ? preferred : fallback;
    }

    private String safeGet(Map<String, String> map, String key, String def) {
        if (map == null) return def;
        String v = map.get(key);
        return (v != null && !v.isBlank()) ? v : def;
    }

    private String formatMonto(java.math.BigDecimal monto) {
        java.text.DecimalFormat fmt = new java.text.DecimalFormat("$ #,##0.00",
                new java.text.DecimalFormatSymbols(new java.util.Locale("es", "CO")));
        return fmt.format(monto != null ? monto : java.math.BigDecimal.ZERO);
    }
}
