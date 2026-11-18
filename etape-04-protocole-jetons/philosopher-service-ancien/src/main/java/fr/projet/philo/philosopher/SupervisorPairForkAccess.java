package fr.projet.philo.philosopher;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/** Étape 3 : demande des deux fourchettes ensemble (le comportement dépend du profil du superviseur). */
@Component
@ConditionalOnProperty(name = "philosopher.mode", havingValue = "supervisor-pair")
public class SupervisorPairForkAccess extends SupervisorForkAccess {

    public SupervisorPairForkAccess(RestClient.Builder builder, PhilosopherProperties props) {
        super(builder.baseUrl(props.supervisorUrl()).build(), props, true);
    }
}
