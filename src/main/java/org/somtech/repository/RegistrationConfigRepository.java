package org.somtech.repository;

import org.somtech.config.RegistrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationConfigRepository extends JpaRepository<RegistrationConfig, Long> {
}