import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
/*
Quel est le rôle d’un bouchon (stub) dans un test unitaire et pourquoi est-il utilisé dans cet exemple ?
*/
public class CommandeTest {

    // =====================================================
    // CLASSE TESTÉE
    // =====================================================
    class Commande {

        private ServiceReduction serviceReduction;

        public Commande(ServiceReduction serviceReduction) {
            this.serviceReduction = serviceReduction;
        }

        public double calculerPrix(double prix, int clientId) {
            double reduction = serviceReduction.getReduction(clientId);
            return prix * (1 - reduction);
        }
    }


    // =====================================================
    // DÉPENDANCE
    // =====================================================
    class ServiceReduction {

        public double getReduction(int clientId) {
            // Accès réel à une base de données...
            return 0;
        }
    }


    // =====================================================
    // BOUCHON (STUB)
    // =====================================================
    class ServiceReductionStub extends ServiceReduction {

        @Override
        public double getReduction(int clientId) {
            return 0.20;  // réponse prédéfinie
        }
    }


    // =====================================================
    // TEST
    // =====================================================
    @Test
    void testCalculerPrix() {

        // Création du bouchon
        ServiceReductionStub stub = new ServiceReductionStub();

        // Injection du bouchon comme dépendance
        Commande commande = new Commande(stub);

        // Exécution
        double resultat = commande.calculerPrix(100, 1);

        // Oracle
        assertEquals(80, resultat);
    }
}