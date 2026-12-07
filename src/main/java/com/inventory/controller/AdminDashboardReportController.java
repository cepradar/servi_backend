package com.inventory.controller;

import com.inventory.service.AdminDashboardReportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reportes/admin")
public class AdminDashboardReportController {

    private final AdminDashboardReportService reportService;

    public AdminDashboardReportController(AdminDashboardReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard/pdf")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> generarReporteDashboard() throws Exception {
        byte[] pdf = reportService.generarPdf();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_PDF);
        headers.setContentDisposition(ContentDisposition.attachment()
                .filename("reporte_administrativo_" + LocalDate.now() + ".pdf").build());
        return ResponseEntity.ok().headers(headers).body(pdf);
    }
}