package com.inventory.service;

import com.inventory.model.Product;
import com.inventory.repository.ProductRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProductImageServiceTest {

    @TempDir
    Path storagePath;

    @Mock
    ProductRepository productRepository;

    ProductImageService service;
    Product product;

    @BeforeEach
    void setUp() {
        service = new ProductImageService(productRepository, storagePath.toString(), 1_000_000);
        product = new Product();
        product.setId("P-1");
        when(productRepository.findById("P-1")).thenReturn(Optional.of(product));
    }

    @Test
    void uploadDecodesAndPersistsImageOutsideDatabase() throws Exception {
        byte[] png = validPng();
        MockMultipartFile upload = new MockMultipartFile("file", "product.png", "image/png", png);
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.upload("P-1", upload);

        assertTrue(product.getImagePath().endsWith(".png"));
        assertTrue(Files.isRegularFile(storagePath.resolve(product.getImagePath())));
        verify(productRepository).save(product);
        var storedImage = service.getImage("P-1", true);
        assertEquals("image/png", storedImage.contentType());
    }

    @Test
    void rejectsNonImageDataEvenWhenClientClaimsPng() {
        MockMultipartFile upload = new MockMultipartFile("file", "fake.png", "image/png", new byte[] {1, 2, 3});

        assertThrows(IllegalArgumentException.class, () -> service.upload("P-1", upload));
        assertFalse(Files.exists(storagePath.resolve("fake.png")));
    }

    @Test
    void rejectsImagesOverConfiguredLimit() throws Exception {
        ProductImageService limitedService = new ProductImageService(productRepository, storagePath.toString(), 4);
        MockMultipartFile upload = new MockMultipartFile("file", "large.png", "image/png", validPng());

        assertThrows(IllegalArgumentException.class, () -> limitedService.upload("P-1", upload));
    }

    @Test
    void replacementRemovesPreviousFileAndDeleteClearsAssociation() throws Exception {
        when(productRepository.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        MockMultipartFile firstUpload = new MockMultipartFile("file", "first.png", "image/png", validPng());
        service.upload("P-1", firstUpload);
        String oldImage = product.getImagePath();
        Path oldFile = storagePath.resolve(oldImage);

        service.upload("P-1", firstUpload);
        String newImage = product.getImagePath();
        Path newFile = storagePath.resolve(newImage);

        assertFalse(Files.exists(oldFile));
        assertTrue(Files.isRegularFile(newFile));
        service.delete("P-1");
        assertNull(product.getImagePath());
        assertFalse(Files.exists(newFile));
    }

    private byte[] validPng() throws Exception {
        BufferedImage image = new BufferedImage(2, 2, BufferedImage.TYPE_INT_ARGB);
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(image, "png", output);
        return output.toByteArray();
    }
}
