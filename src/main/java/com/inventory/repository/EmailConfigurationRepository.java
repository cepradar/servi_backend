package com.inventory.repository;

import com.inventory.model.EmailConfiguration;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailConfigurationRepository extends JpaRepository<EmailConfiguration, Long> {
}