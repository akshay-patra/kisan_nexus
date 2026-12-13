package com.kisannexus.finance;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Ensures the default platform fee configuration exists via an explicit write transaction at startup
 * so read-only queries never attempt database writes.
 */
@Component
public class PlatformFeeConfigInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(PlatformFeeConfigInitializer.class);

    private final FinanceService financeService;

    public PlatformFeeConfigInitializer(FinanceService financeService) {
        this.financeService = financeService;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            financeService.getOrCreateDefaultFeeConfig();
        } catch (RuntimeException ex) {
            log.warn("Deferred DEFAULT PlatformFeeConfig bootstrap during startup: {}", ex.getMessage());
        }
    }
}
