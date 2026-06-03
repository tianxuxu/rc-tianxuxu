package com.rcTxx.notification.repository;

import com.rcTxx.notification.model.SupplierConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SupplierConfigRepository extends JpaRepository<SupplierConfig, Long> {

    Optional<SupplierConfig> findBySupplierCode(String supplierCode);
}
