package fr.projet.philo.philosopher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import fr.projet.philo.common.EventType;
import fr.projet.philo.common.PhilosopherEvent;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class HttpEventSinkTest {

    private final PhilosopherEvent event = new PhilosopherEvent(3, EventType.HUNGRY, 5, Instant.parse("2026-01-01T10:00:00Z"));

    @Test
    void reessaieApresUneErreurPuisReussit() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://monitor");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        server.expect(requestTo("http://monitor/events")).andRespond(withServerError());
        server.expect(requestTo("http://monitor/events")).andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.philosopherId").value(3))
                .andExpect(jsonPath("$.type").value("HUNGRY"))
                .andExpect(jsonPath("$.lamport").value(5))
                .andRespond(withSuccess());

        new HttpEventSink(builder.build(), 1).send(event);

        server.verify();
    }

    @Test
    void abandonneApresLeNombreMaxDeTentatives() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://monitor");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        for (int i = 0; i < HttpEventSink.MAX_ATTEMPTS; i++) {
            server.expect(requestTo("http://monitor/events")).andRespond(withServerError());
        }

        assertThatThrownBy(() -> new HttpEventSink(builder.build(), 1).send(event)).isInstanceOf(RuntimeException.class);

        server.verify();
        assertThat(HttpEventSink.MAX_ATTEMPTS).isEqualTo(3);
    }
}
