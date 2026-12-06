package com.inventory.controller;

import com.inventory.dto.PublicProductDto;
import com.inventory.dto.PublicProductPageDto;
import com.inventory.repository.ProductRepository;
import com.inventory.service.ProductImageService;
import com.inventory.service.ProductImageService.StoredImage;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.List;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/api/public/productos")
public class PublicProductController {

    private final ProductRepository productRepository;
    private final ProductImageService productImageService;

    public PublicProductController(ProductRepository productRepository, ProductImageService productImageService) {
        this.productRepository = productRepository;
        this.productImageService = productImageService;
    }

    @GetMapping
    public ResponseEntity<?> list(
            @RequestParam(defaultValue = "") String search,
            @RequestParam(required = false) String categoryId,
            @RequestParam(required = false) Long applianceTypeId,
            @RequestParam(defaultValue = "name") String sortBy,
            @RequestParam(defaultValue = "asc") String direction,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        if (page < 0 || page > 100_000 || size < 1 || size > 50) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "La paginación solicitada no es válida."));
        }
        if (search.length() > 100 || (categoryId != null && categoryId.length() > 255)) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "Los filtros solicitados no son válidos."));
        }
        if (!List.of("name", "price").contains(sortBy)) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "El campo de ordenamiento no es válido."));
        }
        Sort.Direction sortDirection;
        try {
            sortDirection = Sort.Direction.fromString(direction);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Map.of("message", "La dirección de ordenamiento no es válida."));
        }
        var pageable = PageRequest.of(page, size, Sort.by(sortDirection, sortBy));
        var products = productRepository.findPublicProducts(
                search.trim(), categoryId == null || categoryId.isBlank() ? null : categoryId.trim(), applianceTypeId, pageable);
        return ResponseEntity.ok(new PublicProductPageDto(products));
    }

    @GetMapping("/categorias")
    public List<java.util.Map<String, String>> categories() {
        return productRepository.findCategoriesWithActiveProducts().stream()
                .filter(category -> category.getName() != null && !category.getName().isBlank())
                .map(category -> java.util.Map.of("id", category.getId(), "name", category.getName()))
                .toList();
    }

    @GetMapping("/tipos-electrodomestico")
    public List<java.util.Map<String, Object>> applianceTypes() {
        return productRepository.findApplianceTypesWithActiveProducts().stream()
                .map(type -> java.util.Map.<String, Object>of("id", type.getId(), "name", type.getNombre()))
                .toList();
    }

    @GetMapping("/{id}")
    public ResponseEntity<PublicProductDto> detail(@PathVariable String id) {
        return productRepository.findPublicProductById(id)
                .map(product -> ResponseEntity.ok(new PublicProductDto(product)))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }

    @GetMapping("/{id}/imagen")
    public ResponseEntity<Resource> image(@PathVariable String id) throws IOException {
        try {
            StoredImage image = productImageService.getImage(id, true);
            Resource resource = new FileSystemResource(image.path());
            return ResponseEntity.ok()
                    .contentType(MediaType.parseMediaType(image.contentType()))
                    .contentLength(image.path().toFile().length())
                    .cacheControl(CacheControl.noCache())
                    .header("X-Content-Type-Options", "nosniff")
                    .body(resource);
        } catch (NoSuchElementException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
