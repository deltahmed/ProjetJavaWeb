// Première classe tes

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

/*
 Frameworks de test : JUnit
 JUnit est un exemple de framework de test 
 Il permet l'automatisation des tests  pour  Java. Ce qu’il offre :
	1. des assertions expressives pour automatiser le verdict,
	
	2. la visualisation du verdict,
	 
	 * Le package Test contient les tests, ne pas polluer 
	 * le code
	 * livrer le code avec ou sans test
	 * */
/*
Une classe de test pour une classe testée (ou une méthode testée)
Il peut y avoir plusieurs classes de test pour une même classe testée
Elle contient les méthodes de test
  */


/*
Une méthode de test s'intéressent à un seul comportement
Une méthode de test = un cas de test
Elle fait appel à une ou plusieurs méthodes de la classe du système à
tester 
Le corps de la méthode de test :
   * Conguration initiale
   * Une donnée de test
   * Un ou plusieurs paramètres pour appeler la méthode testée
   * Un oracle permettant un verdict automatique (i.e., les assertions)
    * Il faut construire le résultat attendu
    *  Ou vérier des propriétés sur le résultat obtenu
     * Elles sont indépendantes les unes des autres
     * Elles seront appelées par JUnit, dans un ordre quelconque
 * 
 * 
 * */
class TestC1 {

	// Instance de la classe à tester
    private static Calculatrice calculatrice=new Calculatrice();

    //Commentez toutes les annotations et expliquer chaque méthode.
    @BeforeEach
    void setUp() {
        
        System.out.println("Prochain Test");
        
    }
    @AfterEach
    void tearDown() {
        calculatrice = new Calculatrice();
        System.out.println("Test fini");
        System.out.println("================");
    }
    @BeforeAll
    static void setUpOnce() {
    	System.out.println("*********Début des tests*******");
     
    	
    }

    @AfterAll
    static void tearDownOnce() {
     	System.out.println("*******Fin des tests*****");
     	
    }

    // Test unitaire : vérifie que l'addition fonctionne correctement
    @Test
    void testAdditionner() {
        int resultat = calculatrice.add(2, 3);
        // assertEquals(valeur attendue, valeur obtenue)
        assertEquals(resultat, 5);
    }
    
    @Test
    void testDiviser_1ParZero() {
        // assertThrows vérifie qu'une exception du type indiqué est levée
        assertThrows(IllegalArgumentException.class, () -> {
            calculatrice.division_1(10, 0);
        });
    }
    @Test
    void testDiviser_2ParZero() {
    	int resultat = calculatrice.division_2(20, 2);
        // assertEquals(valeur attendue, valeur obtenue)
        assertEquals( resultat, 10);
    }
    @Test
    void testDiviser_22ParZero() {
    	
    	// assertThrows vérifie qu'une exception du type indiqué est levée
        assertThrows(IllegalArgumentException.class, () -> {
            calculatrice.division_2(10, 0);
        });
    }
    
    @Test
    void testDiviser_23ParZero() {
    	
    	// assertThrows vérifie qu'une exception du type indiqué est levée
        assertThrows(IllegalArgumentException.class, () -> {
            calculatrice.division_1(10, 0);
        });
    }
}
