package com.inventory.controller;

import com.inventory.service.ProductImageService;
import com.inventory.service.ProductImageService.StoredImage;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/products/{id}/image")
public class ProductImageController {

    private final ProductImageService productImageService;

    public ProductImageController(ProductImageService productImageService) {
        this.productImageService = productImageService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyAuthority('inventory.update','products.update')")
    public ResponseEntity<?> upload(@PathVariable String id, @RequestParam("file") MultipartFile file) {
        try {
            productImageService.upload(id, file);
            return ResponseEntity.ok(Map.of("imageUrl", "/api/public/productos/" + id + "/imagen"));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "No se pudo guardar la imagen."));
        }
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('inventory.read','products.read')")
    public ResponseEntity<Resource> get(@PathVariable String id) throws IOException {
        try {
            StoredImage image = productImageService.getImage(id, false);
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(image.contentType()))
                    .contentLength(image.path().toFile().length())
                    .cacheControl(CacheControl.noCache())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(new FileSystemResource(image.path()));
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }

    @DeleteMapping
    @PreAuthorize("hasAnyAuthority('inventory.update','products.update')")
    public ResponseEntity<?> delete(@PathVariable String id) {
        try {
            productImageService.delete(id);
            return ResponseEntity.noContent().build();
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "No se pudo eliminar la imagen."));
        }
    }
}
