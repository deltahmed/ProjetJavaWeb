package fr.projet.philo.etape4;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import fr.projet.philo.etape33.node.HttpTransport;
import fr.projet.philo.etape33.protocol.Message;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import com.github.tomakehurst.wiremock.client.WireMock;

/**
 * RÉSILIENCE du transport face à un pair défaillant simulé par WireMock : 500, réponse lente, connexion coupée.
 * Dans tous les cas : pas d'exception qui remonte, pas d'accusé de réception sans 2xx, et reprise dès que le pair revient.
 */
@Tag("resilience")
class TransportWireMockTest {

    private WireMockServer peer;
    private HttpTransport transport;
    private final Message.Token token = new Message.Token("T1-v1", 0, 1, 1, Map.of(), 5, Map.of());

    @BeforeEach
    void start() {
        peer = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        peer.start();
        WireMock.configureFor("localhost", peer.port());
        // Le transport adresse le pair d'indice 1 ; l'indice 0 est « moi »
        transport = new HttpTransport(0, List.of("http://localhost:1", "http://localhost:" + peer.port()), 4);
    }

    @AfterEach
    void stop() {
        transport.close();
        peer.stop();
    }

    @Test
    void deuxErreurs500PuisSuccesLeRetentativeAboutitEtAccuse() {
        peer.stubFor(post(urlEqualTo("/protocol/token")).inScenario("flaky").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withStatus(500)).willSetStateTo("1"));
        peer.stubFor(post(urlEqualTo("/protocol/token")).inScenario("flaky").whenScenarioStateIs("1")
                .willReturn(aResponse().withStatus(500)).willSetStateTo("2"));
        peer.stubFor(post(urlEqualTo("/protocol/token")).inScenario("flaky").whenScenarioStateIs("2")
                .willReturn(aResponse().withStatus(200)));
        AtomicInteger acks = new AtomicInteger();
        transport.send(1, token, acks::incrementAndGet);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(acks.get()).isEqualTo(1));
        peer.verify(3, postRequestedFor(urlEqualTo("/protocol/token")));
    }

    @Test
    void pairToujoursEnErreurOnAbandonneSansAccuseEtSansExceptionPuisReprise() {
        peer.stubFor(post(urlEqualTo("/protocol/token")).willReturn(aResponse().withStatus(500)));
        AtomicInteger acks = new AtomicInteger();
        transport.send(1, token, acks::incrementAndGet);
        await().atMost(Duration.ofSeconds(20)).until(() -> transport.failed() == 1);
        assertThat(acks.get()).isZero();                                 // jamais d'accusé sans 2xx
        peer.resetAll();                                                 // le pair revient
        peer.stubFor(post(urlEqualTo("/protocol/token")).willReturn(aResponse().withStatus(200)));
        transport.send(1, token, acks::incrementAndGet);                 // la retransmission du nœud (même msgId)
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> assertThat(acks.get()).isEqualTo(1));
    }

    @Test
    void connexionCoupeeEstRetentee() {
        peer.stubFor(post(urlEqualTo("/protocol/token")).inScenario("reset").whenScenarioStateIs(Scenario.STARTED)
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)).willSetStateTo("ok"));
        peer.stubFor(post(urlEqualTo("/protocol/token")).inScenario("reset").whenScenarioStateIs("ok")
                .willReturn(aResponse().withStatus(200)));
        AtomicInteger acks = new AtomicInteger();
        transport.send(1, token, acks::incrementAndGet);
        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(acks.get()).isEqualTo(1));
    }

    @Test
    void reponseTropLenteDepasseLeTimeoutDeLecture() {
        peer.stubFor(post(urlEqualTo("/protocol/token")).willReturn(aResponse().withStatus(200).withFixedDelay(4000)));
        AtomicInteger acks = new AtomicInteger();
        HttpTransport slow = new HttpTransport(0, List.of("http://localhost:1", "http://localhost:" + peer.port()), 1);
        slow.send(1, token, acks::incrementAndGet);
        await().atMost(Duration.ofSeconds(10)).until(() -> slow.failed() == 1);   // timeout de lecture 2 s < 4 s
        assertThat(acks.get()).isZero();
        slow.close();
    }
}
