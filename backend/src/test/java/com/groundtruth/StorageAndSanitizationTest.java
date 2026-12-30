package com.groundtruth;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.model.Evidence;
import com.groundtruth.service.StorageService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class StorageAndSanitizationTest {

    @TempDir
    Path tempDir;

    @Test
    void rejectsSpoofedMaliciousPayloadClaimingToBeJpeg() {
        AppProperties props = new AppProperties();
        props.getStorage().setLocalUploadDir(tempDir.toString());
        StorageService service = new StorageService(props, new ObjectMapper());

        MockMultipartFile spoofed = new MockMultipartFile(
                "photo", "evil.jpg", "image/jpeg",
                "<script>alert('xss')</script>".getBytes(StandardCharsets.UTF_8)
        );

        assertThrows(IllegalArgumentException.class, () -> service.storeEvidencePhoto(spoofed));
    }

    @Test
    void stripsMetadataResizesAndStoresPrivateOriginalAndSanitizedCopy() throws Exception {
        AppProperties props = new AppProperties();
        props.getStorage().setLocalUploadDir(tempDir.toString());
        props.getStorage().setMaxImageDimension(800);
        StorageService service = new StorageService(props, new ObjectMapper());

        BufferedImage img = new BufferedImage(1600, 1200, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.DARK_GRAY);
        g.fillRect(0, 0, 1600, 1200);
        g.dispose();

        ByteArrayOutputStream rawOut = new ByteArrayOutputStream();
        ImageIO.write(img, "png", rawOut);

        MockMultipartFile upload = new MockMultipartFile(
                "photo", "pothole.png", "image/png", rawOut.toByteArray()
        );

        StorageService.StoredFile stored = service.storeEvidencePhoto(upload);
        assertNotNull(stored.originalFilename());
        assertNotNull(stored.sanitizedFilename());
        assertEquals("image/jpeg", stored.contentType());

        byte[] sanitized = service.loadSanitizedBytes(stored.sanitizedFilename());
        assertNotNull(sanitized);
        BufferedImage decodedSanitized = ImageIO.read(new ByteArrayInputStream(sanitized));
        assertNotNull(decodedSanitized);
        assertEquals(800, decodedSanitized.getWidth());
        assertEquals(600, decodedSanitized.getHeight());
    }

    @Test
    void enforcesStrictTrustedHostValidationForRemoteCloudinaryUrls() throws Exception {
        AppProperties props = new AppProperties();
        props.getStorage().setLocalUploadDir(tempDir.toString());
        StorageService service = new StorageService(props, new ObjectMapper());

        assertTrue(service.isTrustedCloudinaryUrl("https://res.cloudinary.com/demo/image/upload/v1/sample.jpg"));
        assertFalse(service.isTrustedCloudinaryUrl("http://res.cloudinary.com/demo/image/upload/v1/sample.jpg"));
        assertFalse(service.isTrustedCloudinaryUrl("https://169.254.169.254/latest/meta-data"));
        assertFalse(service.isTrustedCloudinaryUrl("https://evil.example.com/payload.jpg"));

        Evidence untrusted = new Evidence();
        untrusted.setUrl("https://169.254.169.254/latest/meta-data");
        assertNull(service.loadSanitizedBytes(untrusted));
    }
}
