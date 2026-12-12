package com.kisannexus.finance;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface PlatformFeeConfigRepository extends JpaRepository<PlatformFeeConfig, Long> {
    Optional<PlatformFeeConfig> findByConfigKey(String configKey);
}
