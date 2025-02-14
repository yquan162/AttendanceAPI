package org.somtech.repository;

import org.somtech.model.RegistrationConfig;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RegistrationConfigRepository extends JpaRepository<RegistrationConfig, Long> {
}