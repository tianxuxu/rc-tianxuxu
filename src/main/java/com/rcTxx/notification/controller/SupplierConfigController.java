package com.rcTxx.notification.controller;

import com.rcTxx.notification.model.SupplierConfig;
import com.rcTxx.notification.repository.SupplierConfigRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/suppliers")
public class SupplierConfigController {

    private final SupplierConfigRepository repository;

    public SupplierConfigController(SupplierConfigRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    public List<SupplierConfig> listAll() {
        return repository.findAll();
    }

    @GetMapping("/{supplierCode}")
    public ResponseEntity<SupplierConfig> get(@PathVariable String supplierCode) {
        return repository.findBySupplierCode(supplierCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public ResponseEntity<SupplierConfig> create(@RequestBody SupplierConfig config) {
        if (repository.findBySupplierCode(config.getSupplierCode()).isPresent()) {
            return ResponseEntity.status(HttpStatus.CONFLICT).build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(repository.save(config));
    }

    @PutMapping("/{supplierCode}")
    public ResponseEntity<SupplierConfig> update(@PathVariable String supplierCode, @RequestBody SupplierConfig config) {
        return repository.findBySupplierCode(supplierCode)
                .map(existing -> {
                    existing.setName(config.getName());
                    existing.setBaseUrl(config.getBaseUrl());
                    existing.setDefaultHeaders(config.getDefaultHeaders());
                    existing.setTimeoutMs(config.getTimeoutMs());
                    existing.setMaxRetries(config.getMaxRetries());
                    existing.setRateLimitQps(config.getRateLimitQps());
                    existing.setEnabled(config.isEnabled());
                    return ResponseEntity.ok(repository.save(existing));
                })
                .orElse(ResponseEntity.notFound().build());
    }
}
