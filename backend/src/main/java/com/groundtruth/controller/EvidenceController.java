package com.groundtruth.controller;

import com.groundtruth.exception.ResourceNotFoundException;
import com.groundtruth.model.Evidence;
import com.groundtruth.repository.EvidenceRepository;
import com.groundtruth.security.CityAccessValidator;
import com.groundtruth.security.UserPrincipal;
import com.groundtruth.service.StorageService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@RestController
@RequestMapping("/api/v1/evidence")
public class EvidenceController {

    private final EvidenceRepository evidenceRepository;
    private final StorageService storageService;
    private final CityAccessValidator cityAccessValidator;

    public EvidenceController(EvidenceRepository evidenceRepository,
                              StorageService storageService,
                              CityAccessValidator cityAccessValidator) {
        this.evidenceRepository = evidenceRepository;
        this.storageService = storageService;
        this.cityAccessValidator = cityAccessValidator;
    }

    @GetMapping("/{id}/file")
    public ResponseEntity<byte[]> getPublicSafeEvidence(@PathVariable String id) throws IOException {
        Evidence ev = evidenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found: " + id));
        byte[] bytes = storageService.loadSanitizedBytes(ev.getSanitizedFilename());
        if (bytes == null) {
            throw new ResourceNotFoundException("Sanitized evidence file unavailable.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.maxAge(1, TimeUnit.HOURS).cachePublic())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"evidence-" + id + ".jpg\"")
                .body(bytes);
    }

    @GetMapping("/{id}/original")
    @PreAuthorize("hasAnyRole('REVIEWER','CITY_ADMIN','PLATFORM_ADMIN')")
    public ResponseEntity<byte[]> getOriginalEvidence(@PathVariable String id,
                                                      @AuthenticationPrincipal UserPrincipal principal) throws IOException {
        Evidence ev = evidenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence not found: " + id));
        cityAccessValidator.assertCanAccessCity(principal, ev.getCityId());
        byte[] bytes = storageService.loadOriginalBytes(ev.getOriginalFilename());
        if (bytes == null) {
            throw new ResourceNotFoundException("Original evidence file unavailable.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(ev.getContentType() != null ? ev.getContentType() : "image/jpeg"))
                .cacheControl(CacheControl.noStore())
                .body(bytes);
    }
}
