package com.inventory.controller;

import com.inventory.dto.ProductDto;
import com.inventory.model.CategoryProduct;
import com.inventory.model.Product;
import com.inventory.service.CategoriaDeProductosService;
import com.inventory.service.ProductoService;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    @Autowired
    private ProductoService productService;

    @Autowired
    private CategoriaDeProductosService categoryService;

    @PostMapping("/agregar")
    @PreAuthorize("hasAnyAuthority('inventory.create','products.create')")
    public ResponseEntity<?> agregarProducto(@RequestBody ProductDto productDto) {
        try {
            // Convertimos el DTO a la entidad correspondiente para la creación
            Product productoCreado = productService.agregarProducto(productDto);
            // Convertimos la entidad creada de nuevo a un DTO para la respuesta
            ProductDto productoRespuesta = new ProductDto(productoCreado);
            return new ResponseEntity<>(productoRespuesta, HttpStatus.CREATED);
            // CategoriasDeProducto createdCategory = CategoriasDeProductoDto.toCategoria(category);
            // return new ResponseEntity<>(createdCategory, HttpStatus.CREATED);
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("message", e.getMessage()));
        }
    }

    /*
     * @PostMapping("/categoria")
     * public ResponseEntity<Category> agregarCategoria(@RequestBody String nombre)
     * {
     * Category nuevaCategoria = categoryService.crearCategoria(nombre);
     * return ResponseEntity.status(HttpStatus.CREATED).body(nuevaCategoria);
     * }
     * 
     * 
     * @GetMapping("/categorias")
     * public ResponseEntity<List<CategoriasDeProducto>> obtenerCategorias() {
     * List<CategoriasDeProducto> categorias = categoryService.obtenerCategorias();
     * return ResponseEntity.ok(categorias);
     * }
     */

    @GetMapping("/listar")
    @PreAuthorize("hasAnyAuthority('inventory.read','products.read')")
    public ResponseEntity<List<ProductDto>> obtenerProductos() {
        List<ProductDto> productosDTO = productService.obtenerProductos();
        return ResponseEntity.ok(productosDTO);
    }

    @GetMapping("/form-data")
    @PreAuthorize("hasAnyAuthority('inventory.read','products.read')")
    public ResponseEntity<java.util.Map<String, Object>> formData() {
        return ResponseEntity.ok(productService.listarFormData());
    }

    @PutMapping("/actualizar/{id}")
    @PreAuthorize("hasAnyAuthority('inventory.update','products.update')")
    public ResponseEntity<ProductDto> actualizarProducto(
            @PathVariable String id,
            @RequestBody ProductDto productosDto) {
        // Verificar si el producto existe
        Optional<ProductDto> productoExistente = productService.obtenerProductoPorId(id);
        if (productoExistente.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null); // Producto no encontrado
        }

        productosDto.setId(id);

        // Actualizar los campos del producto
        Product producto = ProductDto.toProducto(productosDto);

        // Manejar la categoría si viene en el DTO
        if (productosDto.getCategoryId() != null) {
            CategoryProduct categoria = categoryService.obtenerCategoriaPorId(productosDto.getCategoryId())
                    .orElseThrow(() -> new RuntimeException("Categoría no encontrada"));
            producto.setCategory(categoria); // 👈 ya es la entidad, se asigna directo
        }

        Product productoActualizado = productService.actualizarProducto(productosDto);

        // Convertir el producto actualizado a DTO antes de devolverlo
        ProductDto productoDto = new ProductDto(productoActualizado);
        return ResponseEntity.ok(productoDto);
    }

    @DeleteMapping("/eliminar")
    @PreAuthorize("hasAnyAuthority('inventory.delete','products.delete')")
    public ResponseEntity<Void> eliminarProducto(@RequestBody ProductDto productoDto) {
        try {
            productService.eliminarProducto(productoDto);
            return ResponseEntity.noContent().build(); // 204 No Content
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build(); // 404 Not Found
        }
    }

    @DeleteMapping("/eliminar/{id}")
    @PreAuthorize("hasAnyAuthority('inventory.delete','products.delete')")
    public ResponseEntity<Void> eliminarProductoPorId(@PathVariable String id) {
        try {
            productService.eliminarProductoPorId(id);
            return ResponseEntity.noContent().build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).build();
        }
    }


}