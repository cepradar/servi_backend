package com.inventory.service;

import com.inventory.model.Product;
import com.inventory.repository.ProductRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Iterator;
import java.util.Locale;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class ProductImageService {

    private static final long MAX_IMAGE_PIXELS = 20_000_000L;

    private final ProductRepository productRepository;
    private final Path storageDirectory;
    private final long maxFileSize;

    public ProductImageService(
            ProductRepository productRepository,
            @Value("${app.product-images.storage-path:./product-images}") String storagePath,
            @Value("${app.product-images.max-file-size:5242880}") long maxFileSize) {
        this.productRepository = productRepository;
        this.storageDirectory = Path.of(storagePath).toAbsolutePath().normalize();
        this.maxFileSize = maxFileSize;
    }

    @Transactional(rollbackFor = IOException.class)
    public void upload(String productId, MultipartFile file) throws IOException {
        Product product = findProduct(productId);
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("La imagen está vacía.");
        }
        if (file.getSize() > maxFileSize) {
            throw new IllegalArgumentException("La imagen supera el tamaño máximo permitido.");
        }

        BufferedImage decoded;
        String format;
        byte[] content = file.getBytes();
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(content))) {
            if (input == null) {
                throw new IllegalArgumentException("El archivo no es una imagen JPEG o PNG válida.");
            }
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IllegalArgumentException("Solo se permiten imágenes JPEG o PNG válidas.");
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(input, true, true);
                format = reader.getFormatName().toLowerCase(Locale.ROOT);
                if (!format.equals("jpeg") && !format.equals("jpg") && !format.equals("png")) {
                    throw new IllegalArgumentException("Solo se permiten imágenes JPEG o PNG.");
                }
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || (long) width * height > MAX_IMAGE_PIXELS) {
                    throw new IllegalArgumentException("Las dimensiones de la imagen no son válidas.");
                }
                decoded = reader.read(0);
                if (decoded == null) {
                    throw new IllegalArgumentException("No se pudo decodificar la imagen.");
                }
            } finally {
                reader.dispose();
            }
        } catch (IOException e) {
            throw new IllegalArgumentException("El archivo no contiene una imagen válida.", e);
        }

        String extension = format.equals("png") ? ".png" : ".jpg";
        String newImagePath = UUID.randomUUID() + extension;
        Path temporaryFile = null;
        Path storedFile = resolveStoredPath(newImagePath);
        try {
            Files.createDirectories(storageDirectory);
            temporaryFile = Files.createTempFile(storageDirectory, ".product-image-", ".tmp");
            if (!ImageIO.write(decoded, format.equals("png") ? "png" : "jpeg", temporaryFile.toFile())) {
                throw new IOException("No hay un codificador disponible para esta imagen.");
            }
            try {
                Files.move(temporaryFile, storedFile, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temporaryFile, storedFile);
            }
        } catch (IOException e) {
            if (temporaryFile != null) {
                Files.deleteIfExists(temporaryFile);
            }
            throw e;
        }

        String previousImagePath = product.getImagePath();
        product.setImagePath(newImagePath);
        try {
            productRepository.save(product);
        } catch (RuntimeException e) {
            try {
                Files.deleteIfExists(storedFile);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
        try {
            deleteStoredFileIfUnreferenced(previousImagePath, productId);
        } catch (IOException e) {
            product.setImagePath(previousImagePath);
            try {
                Files.deleteIfExists(storedFile);
            } catch (IOException cleanupError) {
                e.addSuppressed(cleanupError);
            }
            throw e;
        }
    }

    @Transactional(rollbackFor = IOException.class)
    public void delete(String productId) throws IOException {
        Product product = findProduct(productId);
        String imagePath = product.getImagePath();
        if (imagePath == null) {
            return;
        }

        product.setImagePath(null);
        productRepository.save(product);
        deleteStoredFileIfUnreferenced(imagePath, productId);
    }

    @Transactional(readOnly = true)
    public StoredImage getImage(String productId, boolean requireActive) throws IOException {
        Product product = findProduct(productId);
        if (requireActive && !product.isActivo()) {
            throw new NoSuchElementException("Producto no encontrado.");
        }
        if (product.getImagePath() == null) {
            throw new NoSuchElementException("El producto no tiene una imagen.");
        }

        Path image = resolveStoredPath(product.getImagePath());
        if (!Files.isRegularFile(image)) {
            throw new NoSuchElementException("La imagen del producto no está disponible.");
        }
        String contentType = product.getImagePath().endsWith(".png") ? "image/png" : "image/jpeg";
        return new StoredImage(image, contentType);
    }

    private Product findProduct(String productId) {
        return productRepository.findById(productId)
                .orElseThrow(() -> new NoSuchElementException("Producto no encontrado."));
    }

    private Path resolveStoredPath(String imagePath) {
        if (imagePath == null || !imagePath.matches("[a-f0-9-]{36}\\.(png|jpg)")) {
            throw new IllegalArgumentException("La referencia de imagen almacenada no es válida.");
        }
        Path resolved = storageDirectory.resolve(imagePath).normalize();
        if (!resolved.getParent().equals(storageDirectory)) {
            throw new IllegalArgumentException("La referencia de imagen almacenada no es válida.");
        }
        return resolved;
    }

    private void deleteStoredFileIfUnreferenced(String imagePath, String productId) throws IOException {
        if (imagePath != null && !productRepository.existsByImagePathAndIdNot(imagePath, productId)) {
            Files.deleteIfExists(resolveStoredPath(imagePath));
        }
    }

    public record StoredImage(Path path, String contentType) {}
}
