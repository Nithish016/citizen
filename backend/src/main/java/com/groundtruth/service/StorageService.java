package com.groundtruth.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.groundtruth.config.AppProperties;
import com.groundtruth.model.Evidence;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

@Service
public class StorageService {

    private static final Set<String> ALLOWED_CONTENT_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp"
    );
    private static final long MAX_BYTES = 10L * 1024L * 1024L;

    private final AppProperties appProperties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    @Autowired(required = false)
    private MonitoringService monitoringService;

    public StorageService(AppProperties appProperties, ObjectMapper objectMapper) {
        this.appProperties = appProperties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public StoredFile storeEvidencePhoto(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            if (monitoringService != null) monitoringService.recordUploadRejection("EMPTY_FILE");
            throw new IllegalArgumentException("Evidence photo is required.");
        }
        if (file.getSize() > MAX_BYTES) {
            if (monitoringService != null) monitoringService.recordUploadRejection("FILE_TOO_LARGE");
            throw new IllegalArgumentException("Evidence photo exceeds 10 MB limit.");
        }
        String contentType = file.getContentType();
        if (contentType == null || !ALLOWED_CONTENT_TYPES.contains(contentType.toLowerCase())) {
            if (monitoringService != null) monitoringService.recordUploadRejection("UNSUPPORTED_MIME");
            throw new IllegalArgumentException("Only JPEG, PNG, and WebP images are supported.");
        }

        try {
            byte[] rawBytes = file.getBytes();
            BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(rawBytes));
            if (decoded == null || decoded.getWidth() <= 0 || decoded.getHeight() <= 0) {
                if (monitoringService != null) monitoringService.recordUploadRejection("CORRUPT_OR_NON_IMAGE");
                throw new IllegalArgumentException("Uploaded file is not a valid decodable image.");
            }

            byte[] sanitizedBytes = sanitizeAndOptimize(decoded);
            String sha256 = sha256Hex(rawBytes);

            if ("cloudinary".equalsIgnoreCase(appProperties.getStorage().getProvider())
                    && appProperties.getStorage().isConfigured()) {
                StoredFile uploaded = uploadToCloudinary(rawBytes, contentType, sanitizedBytes, sha256);
                if (monitoringService != null) monitoringService.recordUploadOutcome(true);
                return uploaded;
            }

            String baseId = UUID.randomUUID().toString();
            String safeOrigExt = switch (contentType.toLowerCase()) {
                case "image/png" -> ".png";
                case "image/webp" -> ".webp";
                default -> ".jpg";
            };
            String originalFilename = baseId + "_orig" + safeOrigExt;
            String sanitizedFilename = baseId + "_safe.jpg";

            Path baseDir = Paths.get(appProperties.getStorage().getLocalUploadDir()).toAbsolutePath().normalize();
            Path originalsDir = baseDir.resolve("originals");
            Path sanitizedDir = baseDir.resolve("sanitized");
            Files.createDirectories(originalsDir);
            Files.createDirectories(sanitizedDir);

            Files.write(originalsDir.resolve(originalFilename), rawBytes);
            Files.write(sanitizedDir.resolve(sanitizedFilename), sanitizedBytes);

            if (monitoringService != null) monitoringService.recordUploadOutcome(true);
            return new StoredFile(
                    originalFilename,
                    sanitizedFilename,
                    null,
                    "image/jpeg",
                    sanitizedBytes.length,
                    sha256,
                    sanitizedBytes
            );
        } catch (IllegalArgumentException ex) {
            if (monitoringService != null) monitoringService.recordUploadOutcome(false);
            throw ex;
        } catch (IOException ex) {
            if (monitoringService != null) monitoringService.recordUploadOutcome(false);
            throw new IllegalStateException("Failed to store uploaded evidence file.", ex);
        }
    }

    private StoredFile uploadToCloudinary(byte[] rawBytes,
                                          String rawContentType,
                                          byte[] sanitizedBytes,
                                          String sha256) throws IOException {
        String baseId = UUID.randomUUID().toString();
        String sanitizedUrl = sendCloudinaryUpload(
                sanitizedBytes, "image/jpeg", "groundtruth/sanitized", baseId + "_safe", "upload");
        String privateOriginalId = sendCloudinaryUpload(
                rawBytes, rawContentType, "groundtruth/originals", baseId + "_orig", "authenticated");

        return new StoredFile(
                privateOriginalId,
                baseId + "_safe.jpg",
                sanitizedUrl,
                "image/jpeg",
                sanitizedBytes.length,
                sha256,
                sanitizedBytes
        );
    }

    private String sendCloudinaryUpload(byte[] data,
                                        String mimeType,
                                        String folder,
                                        String publicId,
                                        String deliveryType) throws IOException {
        AppProperties.Storage cfg = appProperties.getStorage();
        long timestamp = System.currentTimeMillis() / 1000L;

        Map<String, String> paramsToSign = new TreeMap<>();
        paramsToSign.put("folder", folder);
        paramsToSign.put("public_id", publicId);
        paramsToSign.put("timestamp", String.valueOf(timestamp));
        paramsToSign.put("type", deliveryType);

        StringBuilder signPayload = new StringBuilder();
        for (var entry : paramsToSign.entrySet()) {
            if (!signPayload.isEmpty()) signPayload.append('&');
            signPayload.append(entry.getKey()).append('=').append(entry.getValue());
        }
        signPayload.append(cfg.getCloudinaryApiSecret());
        String signature = sha1Hex(signPayload.toString());

        String dataUri = "data:" + mimeType + ";base64," + Base64.getEncoder().encodeToString(data);
        String formBody = "file=" + urlEncode(dataUri)
                + "&api_key=" + urlEncode(cfg.getCloudinaryApiKey())
                + "&timestamp=" + timestamp
                + "&folder=" + urlEncode(folder)
                + "&public_id=" + urlEncode(publicId)
                + "&type=" + urlEncode(deliveryType)
                + "&signature=" + signature;

        String endpoint = "https://api.cloudinary.com/v1_1/" + cfg.getCloudinaryCloudName() + "/image/upload";
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(endpoint))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formBody))
                .build();
        try {
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() >= 400) {
                throw new IllegalStateException("Cloudinary upload failed with HTTP " + resp.statusCode());
            }
            JsonNode json = objectMapper.readTree(resp.body());
            return json.path("secure_url").asText("");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Cloudinary upload interrupted.", ex);
        }
    }

    public byte[] loadSanitizedBytes(String sanitizedFilename) throws IOException {
        if (sanitizedFilename == null || sanitizedFilename.isBlank()) {
            return null;
        }
        Path baseDir = Paths.get(appProperties.getStorage().getLocalUploadDir()).toAbsolutePath().normalize();
        Path file = baseDir.resolve("sanitized").resolve(Paths.get(sanitizedFilename).getFileName()).normalize();
        if (!file.startsWith(baseDir) || !Files.exists(file)) {
            return null;
        }
        return Files.readAllBytes(file);
    }

    public byte[] loadSanitizedBytes(Evidence ev) throws IOException {
        if (ev == null) {
            return null;
        }
        byte[] local = loadSanitizedBytes(ev.getSanitizedFilename());
        if (local != null) {
            return local;
        }
        if (isTrustedCloudinaryUrl(ev.getUrl())) {
            return fetchRemoteBytes(ev.getUrl());
        }
        return null;
    }

    public byte[] loadOriginalBytes(String originalFilename) throws IOException {
        if (originalFilename == null || originalFilename.isBlank()) {
            return null;
        }
        Path baseDir = Paths.get(appProperties.getStorage().getLocalUploadDir()).toAbsolutePath().normalize();
        Path file = baseDir.resolve("originals").resolve(Paths.get(originalFilename).getFileName()).normalize();
        if (!file.startsWith(baseDir) || !Files.exists(file)) {
            return null;
        }
        return Files.readAllBytes(file);
    }

    public byte[] loadOriginalBytes(Evidence ev) throws IOException {
        if (ev == null) {
            return null;
        }
        byte[] local = loadOriginalBytes(ev.getOriginalFilename());
        if (local != null) {
            return local;
        }
        if (isTrustedCloudinaryUrl(ev.getOriginalFilename()) && appProperties.getStorage().isConfigured()) {
            return downloadAuthenticatedCloudinaryOriginal(ev.getOriginalFilename());
        }
        return null;
    }

    public boolean isTrustedCloudinaryUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return false;
        }
        try {
            URI uri = URI.create(rawUrl.trim());
            return "https".equalsIgnoreCase(uri.getScheme())
                    && "res.cloudinary.com".equalsIgnoreCase(uri.getHost());
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private byte[] fetchRemoteBytes(String rawUrl) throws IOException {
        if (!isTrustedCloudinaryUrl(rawUrl)) {
            return null;
        }
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(rawUrl.trim()))
                .timeout(Duration.ofSeconds(15))
                .GET()
                .build();
        try {
            HttpResponse<byte[]> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return resp.body();
            }
            return null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while fetching remote evidence.", ex);
        }
    }

    private byte[] downloadAuthenticatedCloudinaryOriginal(String secureUrl) throws IOException {
        AppProperties.Storage cfg = appProperties.getStorage();
        String marker = "/image/authenticated/";
        int idx = secureUrl.indexOf(marker);
        if (idx < 0) {
            return null;
        }
        String tail = secureUrl.substring(idx + marker.length());
        if (tail.startsWith("v")) {
            int slash = tail.indexOf('/');
            if (slash > 0) {
                tail = tail.substring(slash + 1);
            }
        }
        int dot = tail.lastIndexOf('.');
        if (dot <= 0 || dot == tail.length() - 1) {
            return null;
        }
        String publicId = tail.substring(0, dot);
        String format = tail.substring(dot + 1);
        long timestamp = System.currentTimeMillis() / 1000L;
        long expiresAt = timestamp + 300L;

        Map<String, String> paramsToSign = new TreeMap<>();
        paramsToSign.put("expires_at", String.valueOf(expiresAt));
        paramsToSign.put("format", format);
        paramsToSign.put("public_id", publicId);
        paramsToSign.put("timestamp", String.valueOf(timestamp));
        paramsToSign.put("type", "authenticated");

        StringBuilder signPayload = new StringBuilder();
        for (var entry : paramsToSign.entrySet()) {
            if (!signPayload.isEmpty()) signPayload.append('&');
            signPayload.append(entry.getKey()).append('=').append(entry.getValue());
        }
        signPayload.append(cfg.getCloudinaryApiSecret());
        String signature = sha1Hex(signPayload.toString());

        String downloadUrl = "https://api.cloudinary.com/v1_1/" + urlEncode(cfg.getCloudinaryCloudName())
                + "/image/download?public_id=" + urlEncode(publicId)
                + "&format=" + urlEncode(format)
                + "&type=authenticated"
                + "&expires_at=" + expiresAt
                + "&api_key=" + urlEncode(cfg.getCloudinaryApiKey())
                + "&timestamp=" + timestamp
                + "&signature=" + signature;

        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(downloadUrl))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .build();
        try {
            HttpResponse<byte[]> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofByteArray());
            if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                return resp.body();
            }
            return null;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IOException("Interrupted while downloading private Cloudinary original.", ex);
        }
    }

    private byte[] sanitizeAndOptimize(BufferedImage src) throws IOException {
        int maxDim = Math.max(400, appProperties.getStorage().getMaxImageDimension());
        int w = src.getWidth();
        int h = src.getHeight();
        int targetW = w;
        int targetH = h;
        if (w > maxDim || h > maxDim) {
            double scale = Math.min((double) maxDim / w, (double) maxDim / h);
            targetW = Math.max(1, (int) Math.round(w * scale));
            targetH = Math.max(1, (int) Math.round(h * scale));
        }

        BufferedImage cleanRgb = new BufferedImage(targetW, targetH, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = cleanRgb.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, targetW, targetH);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(src, 0, 0, targetW, targetH, null);
        g.dispose();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(cleanRgb, "jpg", out);
        return out.toByteArray();
    }

    private String sha256Hex(byte[] bytes) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(bytes));
        } catch (Exception ex) {
            return "";
        }
    }

    private String sha1Hex(String value) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            return HexFormat.of().formatHex(md.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException("SHA-1 unavailable", ex);
        }
    }

    private String urlEncode(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    public record StoredFile(
            String originalFilename,
            String sanitizedFilename,
            String publicSafeUrl,
            String contentType,
            long sizeBytes,
            String sha256Hash,
            byte[] sanitizedBytes
    ) {}
}
