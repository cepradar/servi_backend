package com.inventory.controller;

import com.inventory.dto.NequiPaymentRequest;
import com.inventory.dto.NequiPaymentStatusDto;
import com.inventory.exception.NequiPaymentException;
import com.inventory.payment.nequi.NequiInvalidWebhookException;
import com.inventory.service.NequiPaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/pagos/nequi")
public class NequiPaymentController {

    private final NequiPaymentService service;

    public NequiPaymentController(NequiPaymentService service) {
        this.service = service;
    }

    @PostMapping("/ventas/{ventaId}")
    @PreAuthorize("hasAuthority('ecommerce.read')")
    public NequiPaymentStatusDto iniciar(@PathVariable String ventaId,
                                         @Valid @RequestBody NequiPaymentRequest request,
                                         Authentication authentication) {
        return service.initiate(authentication.getName(), ventaId, request);
    }

    @GetMapping("/ventas/{ventaId}")
    @PreAuthorize("hasAuthority('ecommerce.read')")
    public NequiPaymentStatusDto estado(@PathVariable String ventaId, Authentication authentication) {
        return service.getStatus(authentication.getName(), ventaId);
    }

    @PostMapping("/operativas/ventas/{ventaId}")
    @PreAuthorize("hasAuthority('sales.create')")
    public NequiPaymentStatusDto iniciarOperativo(@PathVariable String ventaId,
                                                   @Valid @RequestBody NequiPaymentRequest request,
                                                   Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return service.initiateOperational(authentication.getName(), admin, ventaId, request);
    }

    @GetMapping("/operativas/ventas/{ventaId}")
    @PreAuthorize("hasAuthority('sales.create')")
    public NequiPaymentStatusDto estadoOperativo(@PathVariable String ventaId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return service.getOperationalStatus(authentication.getName(), admin, ventaId);
    }

    @PostMapping("/operativas/ordenes/{ordenId}")
    @PreAuthorize("hasAuthority('orders.update')")
    public NequiPaymentStatusDto iniciarOrden(@PathVariable String ordenId,
                                              @Valid @RequestBody NequiPaymentRequest request,
                                              Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return service.initiateOrder(authentication.getName(), admin, ordenId, request);
    }

    @GetMapping("/operativas/ordenes/{ordenId}")
    @PreAuthorize("hasAuthority('orders.update')")
    public NequiPaymentStatusDto estadoOrden(@PathVariable String ordenId, Authentication authentication) {
        boolean admin = authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN"));
        return service.getOrderStatus(authentication.getName(), admin, ordenId);
    }

    @PostMapping("/webhook")
    public ResponseEntity<Void> webhook(@RequestBody(required = false) String body,
                                        @RequestHeader Map<String, String> headers) {
        try {
            service.handleWebhook(body == null ? "" : body, headers);
            return ResponseEntity.ok().build();
        } catch (NequiInvalidWebhookException e) {
            return ResponseEntity.badRequest().build();
        } catch (NequiPaymentException e) {
            return ResponseEntity.status(e.getStatus()).build();
        }
    }

    @ExceptionHandler(NequiPaymentException.class)
    public ResponseEntity<Map<String, String>> handle(NequiPaymentException e) {
        Map<String, String> body = new LinkedHashMap<>();
        body.put("code", e.getCode());
        body.put("message", e.getMessage());
        return ResponseEntity.status(e.getStatus()).body(body);
    }
}
