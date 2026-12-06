package com.inventory.service;

import com.inventory.dto.VentaDto;
import com.inventory.dto.VentaDetalleDto;
import com.inventory.dto.VentaDetalleRegistroDto;
import com.inventory.dto.VentaRegistroDto;
import com.inventory.dto.CheckoutRequest;
import com.inventory.dto.CheckoutItemRequest;
import com.inventory.dto.CheckoutResponseDto;
import com.inventory.model.Cliente;
import com.inventory.model.Product;
import com.inventory.model.Sede;
import com.inventory.model.User;
import com.inventory.model.Venta;
import com.inventory.model.VentaDetalle;
import com.inventory.model.OrdenDeServicio;
import com.inventory.repository.ClienteRepository;
import com.inventory.repository.SedeRepository;
import com.inventory.repository.UsuarioSedeRepository;
import com.inventory.repository.VentaRepository;
import com.inventory.repository.VentaDetalleRepository;
import com.inventory.repository.ProductRepository;
import com.inventory.repository.UserRepository;
import com.inventory.repository.OrdenDeServicioRepository;
import com.inventory.exception.CheckoutPriceChangedException;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class VentasService {

    private static final Logger log = LoggerFactory.getLogger(VentasService.class);

    @Autowired private VentaRepository ventaRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private ClienteRepository clienteRepository;
    @Autowired private AuditoriaService auditoriaService;
    @Autowired private VentaDetalleRepository ventaDetalleRepository;
    @Autowired private OrdenDeServicioRepository ordenDeServicioRepository;
    @Autowired private SedeRepository sedeRepository;
    @Autowired private UsuarioSedeRepository usuarioSedeRepository;

    @Value("${app.checkout.online-branch-code:ONLINE}")
    private String onlineBranchCode;

        @Transactional(readOnly = true)
        public java.util.Map<String, Object> listarFormData() {
        java.util.List<com.inventory.dto.ClienteDto> clientes = clienteRepository.findAll().stream()
            .map(com.inventory.dto.ClienteDto::new).collect(java.util.stream.Collectors.toList());
        java.util.List<com.inventory.dto.ProductDto> productos = productRepository.findAll().stream()
            .map(com.inventory.dto.ProductDto::new).collect(java.util.stream.Collectors.toList());
        java.util.List<com.inventory.dto.SedeDto> sedes = sedeRepository.findAll().stream()
            .map(s -> {
                com.inventory.dto.SedeDto d = new com.inventory.dto.SedeDto();
                d.setCodigoSede(s.getCodigoSede());
                d.setNombre(s.getNombre());
                return d;
            }).collect(java.util.stream.Collectors.toList());
        java.util.List<String> formasPago = java.util.List.of("EFECTIVO", "TARJETA", "TRANSFERENCIA", "NEQUI");
        return java.util.Map.of("clientes", clientes, "productos", productos, "sedes", sedes, "formasPago", formasPago);
        }

    /**
     * Valida que el técnico autenticado tenga la orden asignada antes de registrar una venta.
     */
    public void validarAccesoOrdenParaVenta(String ordenId, String username) {
        OrdenDeServicio orden = ordenDeServicioRepository.findById(ordenId)
            .orElseThrow(() -> new RuntimeException("Orden no encontrada: " + ordenId));
        User tecnico = orden.getTecnicoAsignado();
        if (tecnico == null || !tecnico.getUsername().equals(username)) {
            throw new org.springframework.security.access.AccessDeniedException(
                "No tienes permiso para registrar ventas en esta orden");
        }
    }

    /**
     * Registra una nueva venta con ID generado por sede.
     *
     * Flujo thread-safe:
     * 1. Valida que el usuario tenga acceso a la sede indicada.
     * 2. Obtiene lock pesimista sobre la sede para leer/incrementar el consecutivo.
     * 3. Genera el código de venta: V-{CODIGO_SEDE}-{CONSECUTIVO_6_DIGITOS}
     * 4. Incrementa y persiste el consecutivo dentro de la misma transacción.
     * 5. Crea y guarda la venta con los detalles.
     */
    public VentaDto registrarVenta(VentaRegistroDto registroDto) {
        String codigoSede = Objects.requireNonNull(registroDto.getCodigoSede(),
            "codigoSede es obligatorio para registrar una venta").trim().toUpperCase();
        String username = Objects.requireNonNull(registroDto.getUsuarioUsername(), "usuarioUsername");

        log.info("Iniciando registro de venta — usuario: {}, sede: {}", username, codigoSede);

        // ── 1. Validar acceso del usuario a la sede ──────────────────────────
        boolean tieneAcceso = usuarioSedeRepository.existsByUsuarioUsernameAndCodigoSede(username, codigoSede);
        if (!tieneAcceso) {
            log.warn("Acceso denegado: usuario '{}' no tiene acceso a la sede '{}'", username, codigoSede);
            throw new org.springframework.security.access.AccessDeniedException(
                "No tienes acceso para registrar ventas en la sede: " + codigoSede);
        }

        // ── 2. Resolver entidades ─────────────────────────────────────────────
        User usuario = userRepository.findById(username)
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado: " + username));

        String clienteId     = Objects.requireNonNull(registroDto.getClienteId(), "clienteId");
        String tipoDoc        = registroDto.getClienteTipoDocumento();
        Cliente cliente;
        if (tipoDoc != null && !tipoDoc.isBlank()) {
            cliente = clienteRepository.findByNitAndTipoDocumentoId(clienteId, tipoDoc)
                .orElseThrow(() -> new RuntimeException(
                    "Cliente no encontrado: nit=" + clienteId + ", tipo=" + tipoDoc));
        } else {
            cliente = clienteRepository.findByNit(clienteId).stream().findFirst()
                .orElseThrow(() -> new RuntimeException(
                    "Cliente no encontrado: nit=" + clienteId));
        }

        if (registroDto.getDetalles() == null || registroDto.getDetalles().isEmpty()) {
            throw new RuntimeException("La venta debe incluir al menos un detalle");
        }

        // ── 3. Obtener sede con LOCK pesimista (no incrementar aún) ─────
        Sede sede = sedeRepository.findByCodigoSedeParaActualizacion(codigoSede)
            .orElseThrow(() -> new RuntimeException("Sede no encontrada: " + codigoSede));

        if (!sede.isActivo()) {
            throw new IllegalStateException("La sede '" + codigoSede + "' está inactiva");
        }

        // Nota: no incrementamos el consecutivo aquí; lo haremos únicamente cuando
        // se crea una venta nueva (no al anexar detalles a una venta ABIERTA).
        String ventaId = null;

        // ── 4. Construir o reutilizar la venta ABIERTA ────────────────────────
        // Si la venta se origina desde una orden de servicio, intentar anexar a una venta abierta
        Venta venta;
        boolean ventaCreada = false;
        String ordenId = registroDto.getOrdenDeServicioId();
        if (ordenId != null && !ordenId.isBlank()) {
            // Verificar que la orden existe
            OrdenDeServicio orden = ordenDeServicioRepository.findByIdParaActualizacion(ordenId)
                .orElseThrow(() -> new RuntimeException("Orden no encontrada: " + ordenId));
            if (orden.isEntregado()) {
                throw new RuntimeException("No se pueden registrar ventas para una orden ya entregada: " + ordenId);
            }
            // Buscar venta abierta asociada a la orden
            java.util.List<Venta> openVentas = ventaRepository.findOpenVentasByOrdenDeServicioId(ordenId);
            if (!openVentas.isEmpty()) {
                venta = openVentas.get(0); // tomar la más reciente abierta
            } else {
                // Generar ID de venta y aumentar consecutivo en la sede
                int consecutivo = sede.getConsecutivoVentas();
                String prefijoVenta = sede.getPrefijoCodigoVenta() != null && !sede.getPrefijoCodigoVenta().isBlank()
                    ? sede.getPrefijoCodigoVenta().trim().toUpperCase()
                    : "V";
                ventaId = String.format("%s-%s-%06d", codigoSede, prefijoVenta, consecutivo);
                sede.setConsecutivoVentas(consecutivo + 1);
                sedeRepository.save(sede);
                log.info("Consecutivo venta asignado: {} (próximo: {})", ventaId, consecutivo + 1);

                venta = new Venta();
                venta.setId(ventaId);
                venta.setSede(sede);
                venta.setCliente(cliente);
                venta.setUsuario(usuario);
                venta.setFecha(LocalDateTime.now());
                venta.setObservaciones(registroDto.getObservaciones());
                venta.setOrdenDeServicioId(ordenId);
                venta.setEstado("ABIERTA");
                if (registroDto.getFormaPago() != null) venta.setFormaPago(registroDto.getFormaPago());
                if (registroDto.getDescuento() != null) venta.setDescuento(registroDto.getDescuento());
                else venta.setDescuento(java.math.BigDecimal.ZERO);
                venta = ventaRepository.save(venta);
                ventaCreada = true;
            }
        } else {
            // Generar ID de venta y aumentar consecutivo en la sede
            int consecutivo = sede.getConsecutivoVentas();
            String prefijoVenta = sede.getPrefijoCodigoVenta() != null && !sede.getPrefijoCodigoVenta().isBlank()
                ? sede.getPrefijoCodigoVenta().trim().toUpperCase()
                : "V";
            ventaId = String.format("%s-%s-%06d", codigoSede, prefijoVenta, consecutivo);
            sede.setConsecutivoVentas(consecutivo + 1);
            sedeRepository.save(sede);
            log.info("Consecutivo venta asignado: {} (próximo: {})", ventaId, consecutivo + 1);

            venta = new Venta();
            venta.setId(ventaId);
            venta.setSede(sede);
            venta.setCliente(cliente);
            venta.setUsuario(usuario);
            venta.setFecha(LocalDateTime.now());
            venta.setObservaciones(registroDto.getObservaciones());
            venta.setOrdenDeServicioId(registroDto.getOrdenDeServicioId());
            String formaPago = normalizarFormaPago(registroDto.getFormaPago());
            venta.setFormaPago(formaPago);
            venta.setEstado("NEQUI".equals(formaPago) ? "ABIERTA" : "PAGADA");
            if (registroDto.getDescuento() != null) venta.setDescuento(registroDto.getDescuento());
            else venta.setDescuento(java.math.BigDecimal.ZERO);
            Venta ventaGuardada = ventaRepository.save(venta);
            venta = ventaGuardada;
            ventaCreada = true;
        }

        // ── 5. Crear y persistir detalles (si la venta ya existía, se anexan nuevos detalles
        // y si un producto ya figura en la venta se aumenta la cantidad en vez de duplicar la línea)
        java.util.List<VentaDetalle> nuevosGuardados = new java.util.ArrayList<>();

        // Asegurar colección inicializada
        if (venta.getDetalles() == null) {
            venta.setDetalles(new java.util.ArrayList<>());
        }

        for (VentaDetalleRegistroDto detalleDto : registroDto.getDetalles()) {
            if (detalleDto.getProductId() == null) {
                throw new RuntimeException("productId es requerido para cada detalle de venta");
            }
            Product producto = productRepository.findById(detalleDto.getProductId())
                .orElseThrow(() -> new RuntimeException(
                    "Producto no encontrado: " + detalleDto.getProductId()));

            if (producto.getQuantity() < detalleDto.getCantidad()) {
                throw new RuntimeException("Cantidad insuficiente para '" + producto.getName()
                    + "'. Disponible: " + producto.getQuantity());
            }

            // Reducir stock primero
            int cantidadInicial = producto.getQuantity();
            producto.setQuantity(producto.getQuantity() - detalleDto.getCantidad());
            productRepository.save(producto);

            auditoriaService.registrarMovimiento(
                producto.getId(), cantidadInicial, producto.getQuantity(),
                detalleDto.getPrecioUnitario(), detalleDto.getPrecioUnitario(),
                "VC",
                "Venta " + venta.getId() + " — cliente: " + cliente.getNombre() + " " + cliente.getApellido(),
                username,
                venta.getId()
            );

            // Buscar si ya existe una línea para este producto en la venta
            VentaDetalle detalleExistente = null;
            for (VentaDetalle vd : venta.getDetalles()) {
                if (vd.getProduct() != null && vd.getProduct().getId() != null
                        && vd.getProduct().getId().equals(producto.getId())
                        && (vd.getTipoItem() == null || vd.getTipoItem().equalsIgnoreCase("PRODUCTO"))) {
                    detalleExistente = vd;
                    break;
                }
            }

            if (detalleExistente != null) {
                // Aumentar cantidad y recalcular subtotal
                int nuevaCantidad = detalleExistente.getCantidad() + detalleDto.getCantidad();
                detalleExistente.setCantidad(nuevaCantidad);
                java.math.BigDecimal precioRef = detalleExistente.getPrecioUnitario() != null
                    ? detalleExistente.getPrecioUnitario() : detalleDto.getPrecioUnitario();
                detalleExistente.setPrecioUnitario(precioRef != null ? precioRef : java.math.BigDecimal.ZERO);
                detalleExistente.setSubtotal(detalleExistente.getPrecioUnitario().multiply(new java.math.BigDecimal(nuevaCantidad)));
                VentaDetalle saved = ventaDetalleRepository.save(detalleExistente);
                if (saved == null) saved = detalleExistente;
            } else {
                // Crear nueva línea y persistir
                VentaDetalle detalle = new VentaDetalle(venta, producto,
                    detalleDto.getCantidad(), detalleDto.getPrecioUnitario());
                VentaDetalle detalleGuardado = ventaDetalleRepository.save(detalle);
                if (detalleGuardado == null) detalleGuardado = detalle;
                nuevosGuardados.add(detalleGuardado);
            }
        }

        // Anexar nuevas líneas (las existentes ya están en la colección venta.getDetalles())
        if (!nuevosGuardados.isEmpty()) {
            venta.getDetalles().addAll(nuevosGuardados);
        }
        ventaRepository.save(venta);

        log.info("Venta {} procesada para sede {} (creada: {})", venta.getId(), codigoSede, ventaCreada);
        VentaDto resultado = convertirADto(venta);
        resultado.setVentaCreada(ventaCreada);
        return resultado;
    }

    /**
     * Registra un checkout autenticado en una venta ABIERTA, sin aceptar importes del cliente
     * como fuente de verdad ni descontar existencias antes del pago confirmado.
     */
    public CheckoutResponseDto registrarCheckout(CheckoutRequest request, String buyerUsername) {
        Sede sede = sedeRepository.findByCodigoSedeParaActualizacion(onlineBranchCode)
                .orElseThrow(() -> new IllegalStateException("La sede ONLINE no está inicializada."));
        if (!sede.isActivo()) {
            throw new IllegalStateException("La sede ONLINE está inactiva.");
        }

        User buyer = userRepository.findById(buyerUsername)
                .filter(User::isActivo)
                .orElseThrow(() -> new IllegalStateException("La cuenta de comprador no está activa."));
        Cliente cliente = findClientForBuyer(buyer);
        if (Boolean.FALSE.equals(cliente.getActivo())) {
            throw new IllegalStateException("El perfil de cliente está inactivo.");
        }

        Map<String, CheckoutItemRequest> requestedItems = new HashMap<>();
        for (var item : request.getItems()) {
            if (requestedItems.putIfAbsent(item.getProductId(), item) != null) {
                throw new IllegalArgumentException("El carrito contiene productos duplicados.");
            }
        }

        Optional<Venta> previousCheckout = ventaRepository.findByCheckoutKey(request.getIdempotencyKey());
        if (previousCheckout.isPresent()) {
            Venta previous = previousCheckout.get();
            if (!sameCheckout(previous, cliente, requestedItems, buyerUsername)) {
                throw new IllegalStateException("La clave de reintento ya fue usada para otra compra.");
            }
            return new CheckoutResponseDto(previous);
        }

        List<CheckoutItemRequest> items = request.getItems().stream()
                .sorted(Comparator.comparing(CheckoutItemRequest::getProductId))
                .toList();
        List<Product> products = new ArrayList<>();
        Map<String, BigDecimal> unitPrices = new HashMap<>();
        for (CheckoutItemRequest item : items) {
            Product product = productRepository.findById(item.getProductId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "El producto " + item.getProductId() + " ya no está disponible."));
            if (!product.isActivo()) {
                throw new IllegalArgumentException(
                        "El producto " + item.getProductId() + " ya no está disponible.");
            }
            if (!Double.isFinite(product.getPrice()) || product.getPrice() < 0) {
                throw new IllegalStateException("El producto tiene un precio de venta no válido.");
            }

            BigDecimal currentPrice = BigDecimal.valueOf(product.getPrice()).setScale(2, RoundingMode.HALF_UP);
            if (currentPrice.compareTo(item.getExpectedUnitPrice()) != 0) {
                throw new CheckoutPriceChangedException(product.getId());
            }
            if (product.getQuantity() < item.getQuantity()) {
                throw new IllegalArgumentException("Existencias insuficientes para " + product.getName() + ".");
            }
            products.add(product);
            unitPrices.put(product.getId(), currentPrice);
        }

        String checkoutKey = UUID.fromString(request.getIdempotencyKey()).toString();
        int nextSequence = sede.getConsecutivoVentas();
        String prefix = sede.getPrefijoCodigoVenta() == null || sede.getPrefijoCodigoVenta().isBlank()
                ? "V"
                : sede.getPrefijoCodigoVenta().trim().toUpperCase();
        String saleId = String.format("%s-%s-%06d", sede.getCodigoSede(), prefix, nextSequence);
        sede.setConsecutivoVentas(nextSequence + 1);
        sedeRepository.save(sede);

        Venta sale = new Venta();
        sale.setId(saleId);
        sale.setSede(sede);
        sale.setCliente(cliente);
        sale.setUsuario(buyer);
        sale.setFecha(LocalDateTime.now());
        sale.setEstado("ABIERTA");
        sale.setDescuento(BigDecimal.ZERO);
        sale.setCheckoutKey(checkoutKey);

        List<VentaDetalle> details = new ArrayList<>();
        for (Product product : products) {
            CheckoutItemRequest item = requestedItems.get(product.getId());
            BigDecimal price = unitPrices.get(product.getId());
            VentaDetalle detail = new VentaDetalle(sale, product, item.getQuantity(), price);
            detail.setDescuento(BigDecimal.ZERO);
            detail.setImpuesto(BigDecimal.ZERO);
            details.add(detail);
        }
        sale.setDetalles(details);
        Venta saved = ventaRepository.save(sale);
        return new CheckoutResponseDto(saved);
    }

    @Transactional(readOnly = true)
    public List<CheckoutResponseDto> obtenerComprasCliente(String buyerUsername) {
        User buyer = userRepository.findById(buyerUsername)
                .filter(User::isActivo)
                .orElseThrow(() -> new IllegalStateException("La cuenta de comprador no está activa."));
        Cliente cliente = findClientForBuyer(buyer);

        return ventaRepository.findByCliente_IdAndUsuario_UsernameAndCheckoutKeyIsNotNullOrderByFechaDesc(
                cliente.getId(), buyerUsername).stream()
                .map(CheckoutResponseDto::new)
                .toList();
    }

    private Cliente findClientForBuyer(User buyer) {
        String cedula = buyer.getCedula();
        if (cedula == null || cedula.isBlank()) {
            throw new IllegalStateException("Registra el documento de identidad en tu cuenta para comprar.");
        }

        String normalizedBuyerDocument = normalizeDocument(cedula);
        Map<Long, Cliente> exactMatches = new HashMap<>();
        clienteRepository.findByNit(cedula.trim()).forEach(client -> {
            if (normalizeDocument(client.getNit()).equals(normalizedBuyerDocument)) {
                exactMatches.put(client.getId(), client);
            }
        });

        List<Cliente> nitClients = clienteRepository.findAllNitClients();
        nitClients.stream()
                .filter(client -> normalizeDocument(client.getNit()).equals(normalizedBuyerDocument))
                .forEach(client -> exactMatches.put(client.getId(), client));

        if (exactMatches.size() == 1) {
            return exactMatches.values().iterator().next();
        }
        if (exactMatches.size() > 1) {
            throw new IllegalStateException("El documento de tu cuenta coincide con varios perfiles de cliente.");
        }

        Map<Long, Cliente> verifierMatches = new HashMap<>();
        nitClients.stream()
                .filter(client -> {
                    String normalizedClientNit = normalizeDocument(client.getNit());
                    String normalizedClientBase = normalizeDocument(nitBaseWithoutVerifier(client.getNit()));
                    String normalizedBuyerBase = normalizeDocument(nitBaseWithoutVerifier(cedula));
                    return normalizedClientBase.equals(normalizedBuyerDocument)
                            || normalizedClientNit.equals(normalizedBuyerBase);
                })
                .forEach(client -> verifierMatches.put(client.getId(), client));

        if (verifierMatches.size() == 1) {
            return verifierMatches.values().iterator().next();
        }
        if (verifierMatches.size() > 1) {
            throw new IllegalStateException("El documento coincide con varios NIT de clientes.");
        }
        throw new IllegalStateException(
                "No se encontró un perfil de cliente con el mismo documento. Verifica tu cédula/NIT y el dígito verificador.");
    }

    private String normalizeDocument(String document) {
        return document == null ? "" : document.replaceAll("[^A-Za-z0-9]", "").toUpperCase();
    }

    private String nitBaseWithoutVerifier(String nit) {
        if (nit == null) {
            return "";
        }
        int separator = nit.lastIndexOf('-');
        if (separator > 0 && separator < nit.length() - 1) {
            String verifier = nit.substring(separator + 1).trim();
            if (verifier.matches("\\d")) {
                return nit.substring(0, separator);
            }
        }

        String normalizedNit = normalizeDocument(nit);
        if (normalizedNit.matches("\\d{10}")) {
            return normalizedNit.substring(0, normalizedNit.length() - 1);
        }
        return nit;
    }

    private boolean sameCheckout(Venta existing, Cliente cliente, Map<String, CheckoutItemRequest> requestedItems,
                                 String buyerUsername) {
        if (existing.getCliente() == null || !Objects.equals(existing.getCliente().getId(), cliente.getId())
                || existing.getUsuario() == null
                || !Objects.equals(existing.getUsuario().getUsername(), buyerUsername)
                || existing.getDetalles() == null
                || existing.getDetalles().size() != requestedItems.size()) {
            return false;
        }
        for (VentaDetalle detail : existing.getDetalles()) {
            CheckoutItemRequest requested = requestedItems.get(detail.getProduct().getId());
            if (requested == null
                    || !Objects.equals(requested.getQuantity(), detail.getCantidad())
                    || requested.getExpectedUnitPrice() == null
                    || detail.getPrecioUnitario() == null
                    || requested.getExpectedUnitPrice().compareTo(detail.getPrecioUnitario()) != 0) {
                return false;
            }
        }
        return true;
    }

    public BigDecimal calcularTotalVentasAbiertasOrden(String ordenId) {
        return ventaRepository.findByOrdenDeServicioId(ordenId).stream()
                .filter(Venta::isActivo)
                .filter(venta -> "ABIERTA".equals(venta.getEstado()))
                .map(Venta::getTotalVenta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public void confirmarVentasAbiertasDeOrden(String ordenId, String formaPago) {
        for (Venta venta : ventaRepository.findByOrdenDeServicioId(ordenId)) {
            if (!venta.isActivo() || !"ABIERTA".equals(venta.getEstado())) continue;
            venta.setFormaPago(formaPago);
            venta.setEstado("PAGADA");
            ventaRepository.save(venta);
        }
    }

    /** Valida que todas las ventas activas estén pagadas antes de modificar la orden. */
    public void validarPagosOrdenParaEntrega(String ordenId) {
        for (Venta venta : ventaRepository.findByOrdenDeServicioId(ordenId)) {
            if (venta.isActivo() && "ABIERTA".equals(venta.getEstado())) {
                throw new IllegalStateException("La venta " + venta.getId() + " debe pagarse antes de entregar la orden");
            }
        }
    }

    /**
     * Marca como facturadas las ventas pagadas asociadas a una orden cuando ésta se entrega.
     */
    public void facturarVentaPorOrden(String ordenId, String username) {
        if (ordenId == null || ordenId.isBlank()) return;
        validarPagosOrdenParaEntrega(ordenId);
        List<Venta> ventas = ventaRepository.findByOrdenDeServicioId(ordenId);
        for (Venta v : ventas) {
            if (!"PAGADA".equals(v.getEstado())) continue;
            v.setEstado("FACTURADA");
            ventaRepository.save(v);
            log.info("Venta {} asociada a orden {} marcada como FACTURADA por {}", v.getId(), ordenId, username);
        }
    }

    /** Confirma un pago local de una venta abierta. Nequi debe seguir el circuito del proveedor. */
    public VentaDto pagarVenta(String ventaId) {
        return pagarVenta(ventaId, null);
    }

    public VentaDto pagarVenta(String ventaId, String formaPago) {
        var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("sales.create"))) {
            throw new org.springframework.security.access.AccessDeniedException("No tienes permiso para registrar pagos.");
        }
        boolean admin = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        boolean tecnico = auth.getAuthorities().stream().anyMatch(a -> a.getAuthority().equals("ROLE_TECNICO"));
        if (!admin && !tecnico) {
            throw new org.springframework.security.access.AccessDeniedException("No tienes permiso para registrar pagos.");
        }
        Venta venta = ventaRepository.findByIdForUpdate(Objects.requireNonNull(ventaId, "ventaId"))
            .orElseThrow(() -> new RuntimeException("Venta no encontrada: " + ventaId));
        validarAccesoPagoVenta(venta, auth.getName(), admin);
        String formaNormalizada = normalizarFormaPago(formaPago);
        if ("NEQUI".equals(formaNormalizada)) {
            throw new IllegalArgumentException("Nequi requiere iniciar y verificar el cobro con el proveedor.");
        }
        if (!"ABIERTA".equals(venta.getEstado())) {
            throw new IllegalStateException("Solo se puede pagar una venta ABIERTA");
        }
        if (venta.getCheckoutKey() != null) {
            throw new IllegalStateException("Las compras online requieren confirmación del proveedor de pago.");
        }
        venta.setFormaPago(formaNormalizada);
        venta.setEstado("PAGADA");
        return convertirADto(ventaRepository.save(venta));
    }

    public void validarAccesoPagoVenta(Venta venta, String username, boolean admin) {
        if (admin) return;
        if (venta.getOrdenDeServicioId() != null && !venta.getOrdenDeServicioId().isBlank()) {
            validarAccesoOrdenParaVenta(venta.getOrdenDeServicioId(), username);
        } else if (venta.getUsuario() == null || !username.equals(venta.getUsuario().getUsername())) {
            throw new org.springframework.security.access.AccessDeniedException("No tienes permiso para pagar esta venta.");
        }
    }

    private static String normalizarFormaPago(String formaPago) {
        if (formaPago == null || formaPago.isBlank()) {
            throw new IllegalArgumentException("La forma de pago es obligatoria.");
        }
        String normalized = formaPago.trim().toUpperCase();
        if (!List.of("EFECTIVO", "TARJETA", "TRANSFERENCIA", "NEQUI").contains(normalized)) {
            throw new IllegalArgumentException("Forma de pago no válida: " + formaPago);
        }
        return normalized;
    }

    /**
     * Aplica un pago online aprobado y verificado a una venta de checkout. Es idempotente: si la
     * venta ya está pagada o facturada no hace nada. Nunca factura.
     *
     * @return true si esta llamada cambió la venta a PAGADA.
     */
    public boolean confirmarPagoCheckoutAprobado(String ventaId) {
        Venta venta = ventaRepository.findByIdForUpdate(Objects.requireNonNull(ventaId, "ventaId"))
            .orElseThrow(() -> new IllegalStateException("Venta no encontrada: " + ventaId));
        if ("PAGADA".equals(venta.getEstado()) || "FACTURADA".equals(venta.getEstado())) {
            return false;
        }
        if (!"ABIERTA".equals(venta.getEstado()) || !venta.isActivo()) {
            throw new IllegalStateException("La venta " + ventaId + " no admite el pago en su estado actual.");
        }
        if (venta.getCheckoutKey() != null) {
            descontarStockCheckout(venta);
        }
        venta.setEstado("PAGADA");
        venta.setFormaPago("NEQUI");
        ventaRepository.save(venta);
        return true;
    }

    private void descontarStockCheckout(Venta venta) {
        List<VentaDetalle> details = venta.getDetalles().stream()
                .sorted(Comparator.comparing(detail -> detail.getProduct().getId()))
                .toList();
        Map<String, Product> lockedProducts = new HashMap<>();
        Map<String, Integer> quantitiesByProduct = new HashMap<>();
        Map<String, BigDecimal> unitPriceByProduct = new HashMap<>();
        for (VentaDetalle detail : details) {
            String productId = detail.getProduct().getId();
            quantitiesByProduct.merge(productId, detail.getCantidad(), Integer::sum);
            unitPriceByProduct.putIfAbsent(productId, detail.getPrecioUnitario());
        }

        for (String productId : quantitiesByProduct.keySet().stream().sorted().toList()) {
            Product product = lockedProducts.computeIfAbsent(productId, id ->
                    productRepository.findByIdForUpdate(id)
                            .orElseThrow(() -> new IllegalStateException(
                                    "Un producto de la venta ya no existe: " + id)));
            if (!product.isActivo()) {
                throw new IllegalStateException("El producto " + productId + " está inactivo; no se puede pagar la venta.");
            }
            if (product.getQuantity() < quantitiesByProduct.get(productId)) {
                throw new IllegalStateException("Existencias insuficientes para pagar el producto " + product.getName() + ".");
            }
        }

        for (String productId : quantitiesByProduct.keySet().stream().sorted().toList()) {
            Product product = lockedProducts.get(productId);
            int quantityBefore = product.getQuantity();
            int quantityAfter = quantityBefore - quantitiesByProduct.get(productId);
            product.setQuantity(quantityAfter);
            productRepository.save(product);
            auditoriaService.registrarMovimiento(
                    product.getId(),
                    quantityBefore,
                    quantityAfter,
                    unitPriceByProduct.get(productId),
                    unitPriceByProduct.get(productId),
                    "VC",
                    "Venta online " + venta.getId(),
                    "ONLINE",
                    venta.getId());
        }
    }

    /** Anula la venta (activo = false). No se permite si ya fue facturada: requeriría nota crédito. */
    public VentaDto anularVenta(String ventaId, String username) {
        Venta venta = ventaRepository.findById(Objects.requireNonNull(ventaId, "ventaId"))
            .orElseThrow(() -> new RuntimeException("Venta no encontrada: " + ventaId));
        if (!venta.isActivo()) {
            throw new IllegalStateException("La venta ya está anulada");
        }
        if ("FACTURADA".equals(venta.getEstado())) {
            throw new IllegalStateException("No se puede anular una venta ya facturada");
        }
        venta.setActivo(false);
        log.info("Venta {} anulada por {}", ventaId, username);
        return convertirADto(ventaRepository.save(venta));
    }

    /** Obtiene todas las ventas ordenadas por fecha descendente. */
    public List<VentaDto> obtenerTodasVentas() {
        return ventaRepository.findAll().stream()
                .sorted((v1, v2) -> v2.getFecha().compareTo(v1.getFecha()))
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    /** Obtiene ventas de un producto específico. */
    public List<VentaDto> obtenerVentasProducto(String productId) {
        Product producto = productRepository.findById(
                Objects.requireNonNull(productId, "productId"))
            .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
        return ventaDetalleRepository.findByProduct(producto).stream()
                .map(VentaDetalle::getVenta)
                .distinct()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    public List<VentaDto> obtenerVentasProductoUsuario(String productId, String username) {
        productRepository.findById(Objects.requireNonNull(productId, "productId"))
                .orElseThrow(() -> new RuntimeException("Producto no encontrado"));
        return ventaRepository.findVentasByProductIdAndUsername(productId, username).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    /** Obtiene ventas realizadas por un usuario específico. */
    public List<VentaDto> obtenerVentasUsuario(String usuarioUsername) {
        User usuario = userRepository.findById(
                Objects.requireNonNull(usuarioUsername, "usuarioUsername"))
            .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        return ventaRepository.findByUsuario(usuario).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    /** Obtiene ventas en un rango de fechas. */
    public List<VentaDto> obtenerVentasEnRango(LocalDateTime fechaInicio, LocalDateTime fechaFin) {
        return ventaRepository.findVentasByFechaRango(fechaInicio, fechaFin).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    public List<VentaDto> obtenerVentasEnRangoUsuario(LocalDateTime fechaInicio, LocalDateTime fechaFin, String username) {
        return ventaRepository.findVentasByFechaRangoAndUsername(fechaInicio, fechaFin, username).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    /** Busca ventas cuyo cliente coincide (nombre o apellido) con el texto dado. */
    public List<VentaDto> obtenerVentasPorComprador(String nombre) {
        return ventaRepository.findVentasByNombreComprador(nombre).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    public List<VentaDto> obtenerVentasPorCompradorUsuario(String nombre, String username) {
        return ventaRepository.findVentasByNombreCompradorAndUsername(nombre, username).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    /** Obtiene una venta por ID. */
    public VentaDto obtenerVentaPorId(String ventaId) {
        return ventaRepository.findById(Objects.requireNonNull(ventaId, "ventaId"))
                .map(this::convertirADto)
                .orElseThrow(() -> new RuntimeException("Venta no encontrada"));
    }

    /** Obtiene el total de ventas en un rango de fechas. */
    public BigDecimal obtenerTotalVentasEnRango(LocalDateTime fechaInicio, LocalDateTime fechaFin) {
        return ventaRepository.findVentasByFechaRango(fechaInicio, fechaFin).stream()
                .map(Venta::getTotalVenta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal obtenerTotalVentasEnRangoUsuario(LocalDateTime fechaInicio, LocalDateTime fechaFin, String username) {
        return ventaRepository.findVentasByFechaRangoAndUsername(fechaInicio, fechaFin, username).stream()
                .map(Venta::getTotalVenta)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Obtiene las ventas asociadas a una orden de servicio. */
    public List<VentaDto> obtenerVentasPorOrden(String ordenId) {
        return ventaRepository.findByOrdenDeServicioId(ordenId).stream()
                .map(this::convertirADto)
                .collect(Collectors.toList());
    }

    // ── Conversión entidad → DTO ────────────────────────────────────────────

    private VentaDto convertirADto(Venta venta) {
        List<VentaDetalleDto> detallesDto = venta.getDetalles() != null
            ? venta.getDetalles().stream()
                .map(d -> {
                    String tipoItem = d.getTipoItem() != null ? d.getTipoItem() : "PRODUCTO";
                    if (d.getProduct() != null) {
                        return new VentaDetalleDto(
                            d.getProduct().getId(),
                            d.getProduct().getName(),
                            "PRODUCTO",
                            d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal());
                    } else {
                        return new VentaDetalleDto(null, "(ítem desconocido)",
                            tipoItem,
                            d.getCantidad(), d.getPrecioUnitario(), d.getSubtotal());
                    }
                })
                .collect(Collectors.toList())
            : java.util.Collections.emptyList();

        Cliente c = venta.getCliente();
        String nombreComprador   = c != null ? (c.getNombre() + " " + c.getApellido()).trim() : "";
        String telefonoComprador = c != null && c.getTelefono() != null ? c.getTelefono() : "";
        String emailComprador    = c != null && c.getEmail()    != null ? c.getEmail()    : "";

        VentaDto dto = new VentaDto(
            venta.getId(),
            venta.getTotalVenta(),
            nombreComprador,
            telefonoComprador,
            emailComprador,
            venta.getUsuario().getUsername(),
            (venta.getUsuario().getFirstName() != null ? venta.getUsuario().getFirstName() : "")
                + " " + (venta.getUsuario().getLastName() != null ? venta.getUsuario().getLastName() : ""),
            venta.getFecha(),
            venta.getObservaciones(),
            detallesDto
        );
        dto.setOrdenDeServicioId(venta.getOrdenDeServicioId());
        dto.setEstado(venta.getEstado());
        dto.setActivo(venta.isActivo());
        dto.setFormaPago(venta.getFormaPago());
        dto.setDescuento(venta.getDescuento());
        dto.setEstadoFacturacion(venta.getEstadoFacturacion().name());
        dto.setMotivoErrorDian(venta.getMotivoErrorDian());
        if (c != null) {
            dto.setClienteId(String.valueOf(c.getId()));
            dto.setClienteTipoDocumento(c.getTipoDocumentoId());
        }
        if (venta.getSede() != null) {
            dto.setCodigoSede(venta.getSede().getCodigoSede());
            dto.setNombreSede(venta.getSede().getNombre());
        }
        return dto;
    }
}
