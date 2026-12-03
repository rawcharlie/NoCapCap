package com.holdingfetcher;

import com.holdingfetcher.service.PortfolioSyncService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Profile;

@SpringBootApplication
public class HoldingfetcherApplication {

    public static void main(String[] args) {
        SpringApplication.run(HoldingfetcherApplication.class, args);
    }

    @Bean
    @Profile("!test")
    CommandLineRunner run(PortfolioSyncService syncService) {
        return args -> syncService.syncPortfolio();
    }
}
