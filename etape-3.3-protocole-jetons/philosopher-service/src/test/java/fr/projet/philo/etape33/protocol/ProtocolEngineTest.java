package fr.projet.philo.etape33.protocol;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import fr.projet.philo.etape33.protocol.NodeState.Phase;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Règles du moteur, une par une. Aucun thread, aucun réseau, aucune horloge : tout est déterministe. */
class ProtocolEngineTest {

    private static final int N = 5;

    private static ProtocolEngine.Step step(NodeState s, Input in) {
        ProtocolEngine.Step st = ProtocolEngine.step(s, in);
        st.state().checkInvariants();
        return st;
    }

    private static <T extends Effect> List<T> effects(ProtocolEngine.Step st, Class<T> type) {
        return st.effects().stream().filter(type::isInstance).map(type::cast).toList();
    }

    private static Message.Request request(int from, long ts, int needed, int... forks) {
        return new Message.Request(Message.requestId(from, 1, needed), from, ts, 1, List.of(forks[0], forks[1]), needed, ts,
                Map.of());
    }

    private static Message.Token token(int fork, long version, int from, Map<Integer, Long> served) {
        return new Message.Token(Message.tokenId(fork, version), from, fork, version, served, 10, Map.of());
    }

    @Test
    void auDepartChacunDetientLeJetonDeSaFourchette() {
        NodeState s = NodeState.initial(2, N);
        assertThat(s.held()).containsOnlyKeys(2);
        assertThat(s.held().get(2).version()).isZero();
        assertThat(s.phase()).isEqualTo(Phase.IDLE);
    }

    @Test
    void casNominalJeDetiensDejaLesDeuxJetonsJeMangeSansAttendre() {
        // P0 veut {0,1}. Il détient le jeton 0 ; on lui donne le jeton 1 au préalable.
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.TokenReceived(token(1, 1, 1, Map.of()))).state();
        ProtocolEngine.Step st = step(s, new Input.Hunger(5, 1, 0));   // paire donnée dans le désordre : triée {0,1}
        assertThat(st.state().phase()).isEqualTo(Phase.EATING);
        assertThat(st.state().a()).isZero();
        assertThat(st.state().b()).isEqualTo(1);
        assertThat(effects(st, Effect.StartEating.class)).hasSize(1);
        assertThat(st.state().locked()).containsExactlyInAnyOrder(0, 1);
    }

    @Test
    void jeDiffuseMaDemandeAuPlusPetitIndiceEtJeNeDemandePasLautreAvantDeLAvoir() {
        NodeState s = NodeState.initial(3, N);        // détient le jeton 3 ; veut {1, 3}
        ProtocolEngine.Step st = step(s, new Input.Hunger(7, 3, 1));
        List<Effect.BroadcastRequest> broadcasts = effects(st, Effect.BroadcastRequest.class);
        assertThat(broadcasts).hasSize(1);                                  // une seule diffusion : celle de F1
        assertThat(broadcasts.get(0).message().needed()).isEqualTo(1);
        assertThat(broadcasts.get(0).message().ts()).isEqualTo(8);      // max(0, 7) + 1
        assertThat(st.state().phase()).isEqualTo(Phase.WAITING);
        assertThat(st.state().stage()).isEqualTo(1);
    }

    @Test
    void jeCedeMonJetonAuSeulDemandeurEtJeLeRetireDeMonEtatAvantLenvoi() {
        NodeState s = NodeState.initial(1, N);
        ProtocolEngine.Step st = step(s, new Input.RequestReceived(request(4, 9, 1, 1, 4)));
        List<Effect.SendToken> sends = effects(st, Effect.SendToken.class);
        assertThat(sends).hasSize(1);
        assertThat(sends.get(0).to()).isEqualTo(4);
        assertThat(sends.get(0).message().version()).isEqualTo(1);          // version + 1 à chaque transfert
        assertThat(st.state().held()).isEmpty();                            // retiré de MON état : sûreté
        assertThat(st.state().inTransit()).containsKey(1);
    }

    @Test
    void conflitLeJetonVaALaDemandeLaPlusPrioritaireTsPuisId() {
        NodeState s = NodeState.initial(0, N);
        // Deux demandes pour F0 : (ts=5, P3) et (ts=5, P2) : même ts, départage par id → P2
        s = step(s, new Input.RequestReceived(request(3, 5, 0, 0, 3))).state();
        // P0 a déjà cédé à P3 au premier message : on teste le départage à l'arrivée simultanée avec un nœud qui verrouille
        // Ici on rejoue avec un jeton verrouillé puis libéré :
        NodeState owner = NodeState.initial(0, N);
        owner = step(owner, new Input.Hunger(1, 0, 4)).state();             // P0 verrouille F0, attend F4
        owner = step(owner, new Input.RequestReceived(request(3, 5, 0, 0, 3))).state();
        owner = step(owner, new Input.RequestReceived(request(2, 5, 0, 0, 2))).state();
        owner = step(owner, new Input.TokenReceived(token(4, 1, 4, Map.of()))).state();   // P0 mange
        assertThat(owner.phase()).isEqualTo(Phase.EATING);
        ProtocolEngine.Step end = step(owner, new Input.Finished());
        List<Effect.SendToken> sends = effects(end, Effect.SendToken.class);
        assertThat(sends).extracting(Effect.SendToken::to).contains(2);     // P2 avant P3 (ex æquo sur ts)
        assertThat(sends).extracting(Effect.SendToken::to).doesNotContain(3);
    }

    @Test
    void uneDemandePlusAncienneDoubleUnePlusRecente() {
        NodeState owner = NodeState.initial(0, N);
        owner = step(owner, new Input.Hunger(1, 0, 4)).state();
        owner = step(owner, new Input.RequestReceived(request(3, 9, 0, 0, 3))).state();
        owner = step(owner, new Input.RequestReceived(request(1, 4, 0, 0, 1))).state();   // plus ancienne (ts 4 < 9)
        owner = step(owner, new Input.TokenReceived(token(4, 1, 4, Map.of()))).state();
        ProtocolEngine.Step end = step(owner, new Input.Finished());
        assertThat(effects(end, Effect.SendToken.class)).extracting(Effect.SendToken::to).containsExactly(1);
    }

    @Test
    void pendantLeRepasLeJetonEstVerrouilleEtLaCessionEstDifferee() {
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.TokenReceived(token(1, 1, 1, Map.of()))).state();
        s = step(s, new Input.Hunger(5, 0, 1)).state();                      // mange
        ProtocolEngine.Step st = step(s, new Input.RequestReceived(request(4, 6, 0, 0, 4)));
        assertThat(effects(st, Effect.SendToken.class)).isEmpty();           // différé : je mange
        assertThat(st.state().held()).containsKey(0);
        ProtocolEngine.Step end = step(st.state(), new Input.Finished());     // fin du repas : cession
        assertThat(effects(end, Effect.SendToken.class)).extracting(Effect.SendToken::to).containsExactly(4);
    }

    @Test
    void jeNeCedeJamaisMaPremiereFourchetteEnAttendantLaSeconde() {
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.Hunger(5, 0, 3)).state();                      // verrouille F0, attend F3
        ProtocolEngine.Step st = step(s, new Input.RequestReceived(request(2, 1, 0, 0, 2)));   // plus prioritaire que moi
        assertThat(effects(st, Effect.SendToken.class)).isEmpty();
        assertThat(st.state().locked()).contains(0);
    }

    @Test
    void jetonDeVersionPerimeeOuEnDoublonIgnore() {
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.TokenReceived(token(2, 3, 2, Map.of()))).state();
        assertThat(s.held().get(2).version()).isEqualTo(3);
        ProtocolEngine.Step dup = step(s, new Input.TokenReceived(token(2, 3, 2, Map.of())));       // même msgId
        ProtocolEngine.Step old = step(s, new Input.TokenReceived(token(2, 2, 1, Map.of())));       // périmé
        assertThat(effects(dup, Effect.Ignored.class)).hasSize(1);
        assertThat(effects(old, Effect.Ignored.class)).hasSize(1);
        assertThat(dup.state().held().get(2).version()).isEqualTo(3);
        assertThat(old.state().ignored()).isEqualTo(1);
    }

    @Test
    void demandePerimeeDejaServieEstIgnoree() {
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.TokenReceived(token(2, 1, 2, Map.of(4, 10L)))).state();     // P4 a déjà été servi jusqu'à ts=10
        ProtocolEngine.Step st = step(s, new Input.RequestReceived(request(4, 8, 2, 2, 4)));
        assertThat(effects(st, Effect.Ignored.class)).hasSize(1);
        assertThat(effects(st, Effect.SendToken.class)).isEmpty();
    }

    @Test
    void lHorlogeDeLamportSuitMaxLocalDistantPlusUn() {
        NodeState s = NodeState.initial(0, N);
        s = step(s, new Input.RequestReceived(request(3, 50, 3, 3, 4))).state();
        assertThat(s.lamport()).isEqualTo(51);                               // max(0, 50) + 1
        s = step(s, new Input.RequestReceived(request(3, 2, 3, 3, 4))).state();
        assertThat(s.lamport()).isEqualTo(52);                               // max(51, 2) + 1
    }

    @Test
    void releaseOublieLesDemandesPerimeesMaisPasLesPlusRecentes() {
        NodeState s = NodeState.initial(0, N);
        // P3 a une demande ancienne (ts 4) mémorisée pour F2 (que je ne détiens pas)
        s = step(s, new Input.RequestReceived(request(3, 4, 2, 2, 3))).state();
        assertThat(s.pending().get(2)).containsEntry(3, 4L);
        s = step(s, new Input.ReleaseReceived(new Message.Release("L3-1", 3, 4, 5, Map.of()))).state();
        assertThat(s.pending()).doesNotContainKey(2);                        // oubliée
        s = step(s, new Input.RequestReceived(request(3, 9, 2, 2, 3))).state();
        s = step(s, new Input.ReleaseReceived(new Message.Release("L3-1", 3, 4, 5, Map.of()))).state();
        assertThat(s.pending().get(2)).containsEntry(3, 9L);                 // la plus récente reste
    }

    @Test
    void timeoutRediffuseLaMemeDemandeEtRenvoieLesJetonsNonAcquittes() {
        NodeState s = NodeState.initial(1, N);
        s = step(s, new Input.RequestReceived(request(4, 9, 1, 1, 4))).state();             // jeton 1 → P4 en transit
        s = step(s, new Input.Hunger(12, 0, 2)).state();                                   // demande en cours (F0)
        ProtocolEngine.Step st = step(s, new Input.Timeout());
        Message.Request again = effects(st, Effect.BroadcastRequest.class).get(0).message();
        assertThat(again.ts()).isEqualTo(13);
        assertThat(again.seq()).isEqualTo(1);
        assertThat(again.msgId()).isEqualTo(Message.requestId(1, 1, 0));                    // MÊME identifiant
        Message.Token resent = effects(st, Effect.SendToken.class).get(0).message();
        assertThat(resent.msgId()).isEqualTo(Message.tokenId(1, 1));
    }

    @Test
    void accuseDeReceptionFaitOublierLeTransit() {
        NodeState s = NodeState.initial(1, N);
        s = step(s, new Input.RequestReceived(request(4, 9, 1, 1, 4))).state();
        assertThat(step(s, new Input.TokenAcked(1, 99)).state().inTransit()).containsKey(1);   // mauvaise version : sans effet
        assertThat(step(s, new Input.TokenAcked(1, 1)).state().inTransit()).isEmpty();
    }

    @Test
    void gestionDErreursPaireInvalideEtDoubleDemande() {
        NodeState s = NodeState.initial(0, N);
        assertThatThrownBy(() -> ProtocolEngine.step(s, new Input.Hunger(1, 2, 2))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProtocolEngine.step(s, new Input.Hunger(1, 0, 9))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ProtocolEngine.step(s, new Input.Finished())).isInstanceOf(IllegalStateException.class);
        NodeState waiting = ProtocolEngine.step(s, new Input.Hunger(1, 0, 3)).state();
        assertThatThrownBy(() -> ProtocolEngine.step(waiting, new Input.Hunger(2, 0, 3))).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void leMoteurEstPurLeMemeEtatEtLaMemeEntreeDonnentLeMemeResultat() {
        NodeState s = NodeState.initial(1, N);
        Input in = new Input.RequestReceived(request(4, 9, 1, 1, 4));
        assertThat(ProtocolEngine.step(s, in)).isEqualTo(ProtocolEngine.step(s, in));
    }
}
