package ch.bpm.workflow.example.controller;

import ch.bpm.workflow.example.util.ComposeTestSupport;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.IOUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles(value = "local")
@TestPropertySource(
        properties = { "camunda.bpm.job-execution.enabled=false", "camunda.bpm.client.disable-auto-fetching=true",
                "spring.datasource.hikari.jdbc-url=jdbc:h2:mem:CamundaOpenApiRestControllerIT" })
@Testcontainers
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
@Slf4j
class CamundaOpenApiRestControllerIT {

    @Container
    static final ComposeContainer COMPOSE_CONTAINER = ComposeTestSupport
        .composeContainer(CamundaOpenApiRestControllerIT.class)
        .withServices(ComposeTestSupport.LDAP_SERVICE)
        .withExposedService(ComposeTestSupport.LDAP_SERVICE, ComposeTestSupport.LDAP_PORT, Wait.forHealthcheck());

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        ComposeTestSupport.registerLdapProperties(registry, COMPOSE_CONTAINER);
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void getOpenApiFile() throws Exception {
        this.mockMvc.perform(get("/restapi/camunda").with(httpBasic("camunda-admin", "camunda-admin-password")))
            .andExpect(status().isOk())
            .andExpect(content().json(createResponse()));
    }

    @Test
    void getOpenApiUnauthorized() throws Exception {
        this.mockMvc.perform(get("/restapi/camunda")).andExpect(status().isUnauthorized());
    }

    private String createResponse() throws IOException {
        InputStream inputStream = getClass().getResourceAsStream("/openapi.json");
        return IOUtils.toString(inputStream, StandardCharsets.UTF_8);
    }

}
