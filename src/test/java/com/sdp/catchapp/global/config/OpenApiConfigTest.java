package com.sdp.catchapp.global.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.sdp.catchapp.global.security.SecurityConfig;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(classes = {OpenApiConfig.class, SecurityConfig.class, OpenApiConfigTest.WebConfig.class})
@ActiveProfiles("local")
@AutoConfigureMockMvc
class OpenApiConfigTest {

	@Autowired
	MockMvc mockMvc;

	@Test
	void servesSwaggerUiWithoutLogin() throws Exception {
		mockMvc.perform(get("/swagger-ui/index.html"))
				.andExpect(status().isOk());
		mockMvc.perform(get("/v3/api-docs/swagger-config"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.url").value("/v3/api-docs"));
	}

	@Test
	void documentsProtectedEndpointWithoutGrantingAccess() throws Exception {
		mockMvc.perform(get("/v3/api-docs"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.info.title").value("CATch API"))
				.andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
				.andExpect(jsonPath("$.paths['/api/v1/sample'].get.security[0].bearerAuth").isArray());

		mockMvc.perform(get("/api/v1/sample").accept(MediaType.APPLICATION_JSON))
				.andExpect(status().isUnauthorized());
	}

	@TestConfiguration(proxyBeanMethods = false)
	@EnableAutoConfiguration(exclude = DataSourceAutoConfiguration.class)
	@Import(SampleController.class)
	static class WebConfig {
	}

	@RestController
	static class SampleController {

		@GetMapping("/api/v1/sample")
		@SecurityRequirement(name = "bearerAuth")
		String sample() {
			return "sample";
		}
	}
}
