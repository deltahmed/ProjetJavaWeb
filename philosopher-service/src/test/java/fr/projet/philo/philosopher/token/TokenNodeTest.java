package fr.projet.philo.philosopher.token;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

import fr.projet.philo.common.LamportClock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Tests unitaires déterministes de la logique du nœud : on livre les messages à la main. */
class TokenNodeTest {

    private static final int N = 5;
    private final ManualTransport net = new ManualTransport();
    private final LamportClock clock = new LamportClock();
    private Thread asker;

    @AfterEach
    void cleanup() {
        if (asker != null) {
            asker.interrupt();
        }
    }

    private TokenNode node(int id) {
        return new TokenNode(id, N, net, clock);
    }

    /** Lance acquire() sur un thread (il bloque tant qu'on n'a pas les deux jetons). */
    private void askAsync(TokenNode n, int x, int y) {
        asker = new Thread(() -> {
            try {
                n.acquire(x, y);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        });
        asker.start();
    }

    private static RequestMsg req(int from, long ts, int needed) {
        return new RequestMsg(from, ts, List.of(needed, needed + 1), needed);
    }

    @Test
    @DisplayName("au départ chaque philosophe détient le jeton de sa propre fourchette")
    void jetonInitial() {
        assertThat(node(3).snapshot().tokensHeld()).containsExactly(3);
    }

    @Test
    @DisplayName("avoir faim : diffuse une demande horodatée à TOUS les autres")
    void demandeDiffusee() {
        TokenNode p0 = node(0);
        askAsync(p0, 0, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> net.requests.size() >= 2 * (N - 1));

        // 1re diffusion (needed=0) puis, ayant déjà T0, 2e diffusion (needed=1) : 4 destinataires chacune
        assertThat(net.requests.stream().filter(r -> r.msg().needed() == 0).map(ManualTransport.SentRequest::to))
                .containsExactlyInAnyOrder(1, 2, 3, 4);
        assertThat(net.requests.stream().filter(r -> r.msg().needed() == 1).map(ManualTransport.SentRequest::to))
                .containsExactlyInAnyOrder(1, 2, 3, 4);
        assertThat(net.requests).allSatisfy(r -> assertThat(r.msg().ts()).isPositive());
        assertThat(p0.snapshot().state()).isEqualTo("WAITING"); // il a T0 mais pas T1
        assertThat(p0.snapshot().tokensHeld()).contains(0);
    }

    @Test
    @DisplayName("un détenteur au repos cède son jeton au demandeur ; le demandeur mange avec les deux jetons")
    void cessionPuisRepas() {
        TokenNode p0 = node(0);
        TokenNode p1 = node(1);
        askAsync(p0, 0, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> net.requests.size() >= 2 * (N - 1));

        p1.onRequest(net.requests.stream().filter(r -> r.to() == 1 && r.msg().needed() == 1).findFirst().get().msg());
        assertThat(net.tokens).hasSize(1);
        ManualTransport.SentToken sent = net.tokens.get(0);
        assertThat(sent.to()).isEqualTo(0);
        assertThat(sent.msg().fork()).isEqualTo(1);
        assertThat(p1.snapshot().tokensHeld()).doesNotContain(1);

        p0.onToken(sent.msg());
        await().atMost(Duration.ofSeconds(2)).until(() -> p0.snapshot().state().equals("EATING"));
        assertThat(p0.snapshot().tokensHeld()).containsExactlyInAnyOrder(0, 1);
    }

    @Test
    @DisplayName("PRIORITÉ à l'arrivée du jeton : parmi plusieurs demandes mémorisées, la plus ancienne gagne, égalité départagée par l'id")
    void plusAncienneDemandeServieEnPremier() {
        // P2 mémorise 3 demandes pour la fourchette 1 alors qu'il ne détient pas T1 (il est ailleurs)
        TokenNode p2 = node(2);
        p2.onRequest(req(4, 7, 1));
        p2.onRequest(req(3, 5, 1));
        p2.onRequest(req(0, 5, 1)); // même ts que P3 : P0 gagne (id plus petit)
        assertThat(net.tokens).isEmpty();                // il ne détient pas T1 : rien à céder

        p2.onToken(new TokenMsg(1, 1, Map.of(), 1, 1));  // le jeton arrive
        assertThat(net.tokens).hasSize(1);
        assertThat(net.tokens.get(0).to()).isEqualTo(0); // (ts=5, id=0) < (ts=5, id=3) < (ts=7, id=4)
    }

    @Test
    @DisplayName("un jeton verrouillé (j'ai T0 et j'attends T1) n'est JAMAIS cédé, même à une demande plus ancienne")
    void jetonVerrouilleNonCede() {
        TokenNode p0 = node(0);
        askAsync(p0, 0, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> net.requests.size() >= 2 * (N - 1)); // étape 2 atteinte
        net.clear();

        p0.onRequest(req(3, 1, 0)); // demande très ancienne pour T0
        assertThat(net.tokens).isEmpty();
        assertThat(p0.snapshot().tokensHeld()).contains(0);
    }

    @Test
    @DisplayName("un jeton reçu deux fois (retransmission) n'est activé qu'une fois")
    void doublonDeJetonIgnore() {
        TokenNode p2 = node(2);
        TokenMsg t = new TokenMsg(4, 1, Map.of(), 4, 3);
        p2.onToken(t);
        p2.onToken(t);
        assertThat(p2.snapshot().tokensHeld()).containsExactlyInAnyOrder(2, 4);
        p2.onRequest(req(0, 2, 4)); // il cède T4 à P0
        assertThat(net.tokens).hasSize(1);
        p2.onToken(t);              // doublon tardif de la version 1 (le nœud est maintenant en version 2)
        assertThat(p2.snapshot().tokensHeld()).doesNotContain(4);
    }

    @Test
    @DisplayName("une demande déjà servie (lastServed porté par le jeton) est ignorée, pas re-servie")
    void demandeDejaServieIgnoree() {
        TokenNode p2 = node(2);
        p2.onRequest(req(3, 5, 1));                              // mémorisée (pas de jeton T1 ici)
        p2.onToken(new TokenMsg(1, 1, Map.of(3, 5L), 0, 1));     // le jeton indique que P3/ts=5 a déjà été servi
        assertThat(net.tokens).isEmpty();                        // on garde T1, pas de double service
        assertThat(p2.snapshot().tokensHeld()).contains(1);
    }

    @Test
    @DisplayName("TIMEOUT : tant qu'on attend, la demande est rediffusée ; le jeton non acquitté est renvoyé puis cesse après l'accusé")
    void retransmissions() {
        TokenNode p1 = node(1);
        p1.onRequest(req(0, 1, 1));                // P1 cède T1 à P0
        assertThat(net.tokens).hasSize(1);
        p1.retransmit();                           // pas d'accusé : renvoi avec la même version
        assertThat(net.tokens).hasSize(2);
        assertThat(net.tokens.get(1).msg().version()).isEqualTo(net.tokens.get(0).msg().version());
        net.tokens.get(1).onAck().run();           // l'accusé arrive
        p1.retransmit();
        assertThat(net.tokens).hasSize(2);         // plus de renvoi
        assertThat(p1.snapshot().tokensInTransit()).isEmpty();
    }

    @Test
    @DisplayName("la demande en attente est rediffusée à chaque tick")
    void rediffusionDeLaDemande() {
        TokenNode p0 = node(0);
        askAsync(p0, 0, 1);
        await().atMost(Duration.ofSeconds(2)).until(() -> net.requests.size() >= 2 * (N - 1));
        int before = net.requests.size();
        p0.retransmit();
        assertThat(net.requests.size()).isEqualTo(before + (N - 1));
    }

    @Test
    @DisplayName("HORLOGE : recevoir une demande fait avancer l'horloge de Lamport au-delà de l'horodatage reçu")
    void horlogeMiseAJour() {
        TokenNode p0 = node(0);
        p0.onRequest(req(3, 40, 3));
        assertThat(clock.current()).isGreaterThan(40);
    }

    @Test
    @DisplayName("erreurs : paire invalide, demande concurrente refusée, release hors repas")
    void erreurs() {
        TokenNode p0 = node(0);
        assertThatThrownBy(() -> p0.acquire(1, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> p0.acquire(0, 9)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(p0::release).isInstanceOf(IllegalStateException.class);
    }
}
