package com.schwab.eventledger.account.controller;

import com.schwab.eventledger.account.dto.HealthResponse;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Map;

@RestController
public class HealthController {

    private final JdbcTemplate jdbcTemplate;

    public HealthController(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @GetMapping("/health")
    public HealthResponse health() {
        String database = jdbcTemplate.queryForObject("select 'UP'", String.class);
        return new HealthResponse("UP", "account-service", Instant.now(), Map.of("database", database));
    }
}
