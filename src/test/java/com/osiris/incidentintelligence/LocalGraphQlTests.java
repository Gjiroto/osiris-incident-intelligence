package com.osiris.incidentintelligence;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = "spring.flyway.enabled=false")
@ActiveProfiles({"local", "test"})
class LocalGraphQlTests {

	private WebTestClient client;

	@BeforeEach
	void setUp(@Autowired ApplicationContext context) {
		client = WebTestClient.bindToApplicationContext(context).build();
	}

	@Test
	void servesGraphiQlInLocalProfile() {
		String page = "/graphiql?path=/graphql";
		client.get().uri("/graphiql").exchange()
				.expectStatus().isTemporaryRedirect()
				.expectHeader().location(page);
		client.get().uri(page).exchange()
				.expectStatus().isOk()
				.expectHeader().contentTypeCompatibleWith(MediaType.TEXT_HTML);
	}

	@Test
	void servesGraphQlIntrospection() {
		client.post().uri("/graphql").contentType(MediaType.APPLICATION_JSON)
				.bodyValue("{\"query\":\"{ __typename }\"}")
				.exchange().expectStatus().isOk()
				.expectBody().jsonPath("$.data.__typename").isEqualTo("Query")
				.jsonPath("$.errors").doesNotExist();
	}
}
