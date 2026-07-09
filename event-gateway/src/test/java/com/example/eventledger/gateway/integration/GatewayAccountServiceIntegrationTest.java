package com.example.eventledger.gateway.integration;

import com.example.eventledger.account.AccountServiceApplication;
import com.example.eventledger.gateway.events.EventRepository;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:gatewayintegrationdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "spring.jpa.hibernate.ddl-auto=create-drop"
})
class GatewayAccountServiceIntegrationTest {
    private static ConfigurableApplicationContext accountServiceContext;

    @LocalServerPort
    int gatewayPort;

    @Autowired
    TestRestTemplate restTemplate;

    @Autowired
    EventRepository eventRepository;

    @DynamicPropertySource
    static void accountServiceProperties(DynamicPropertyRegistry registry) {
        if (accountServiceContext == null) {
            accountServiceContext = SpringApplication.run(AccountServiceApplication.class,
                    "--server.port=0",
                    "--spring.datasource.url=jdbc:h2:mem:accountintegrationdb;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
                    "--spring.jpa.hibernate.ddl-auto=create-drop",
                    "--spring.h2.console.enabled=false");
        }
        int accountServicePort = accountServiceContext.getEnvironment().getProperty("local.server.port", Integer.class);
        registry.add("account-service.url", () -> "http://localhost:" + accountServicePort);
    }

    @BeforeEach
    void setUp() {
        eventRepository.deleteAll();
    }

    @AfterAll
    static void stopAccountService() {
        if (accountServiceContext != null) {
            accountServiceContext.close();
        }
    }

    @Test
    void submitsEventThroughGatewayAndAppliesItInAccountService() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Trace-Id", "integration-trace-1");

        Map<String, Object> payload = Map.of(
                "eventId", "evt-integration-1",
                "accountId", "acct-integration",
                "type", "CREDIT",
                "amount", new BigDecimal("75.25"),
                "currency", "USD",
                "eventTimestamp", "2026-05-15T14:02:11Z",
                "metadata", Map.of("source", "integration-test")
        );

        ResponseEntity<Map> eventResponse = restTemplate.exchange(
                "http://localhost:" + gatewayPort + "/events",
                HttpMethod.POST,
                new HttpEntity<>(payload, headers),
                Map.class);

        assertThat(eventResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(eventResponse.getHeaders().getFirst("X-Trace-Id")).isEqualTo("integration-trace-1");
        assertThat(eventResponse.getBody()).containsEntry("eventId", "evt-integration-1");

        ResponseEntity<Map> balanceResponse = restTemplate.getForEntity(
                "http://localhost:" + gatewayPort + "/accounts/acct-integration/balance",
                Map.class);

        assertThat(balanceResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(balanceResponse.getBody()).containsEntry("accountId", "acct-integration");
        assertThat(new BigDecimal(balanceResponse.getBody().get("balance").toString()).stripTrailingZeros())
                .isEqualByComparingTo(new BigDecimal("75.25"));
    }
}