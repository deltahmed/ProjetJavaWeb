import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.*;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;


// ======================================================================
// TP JUnit 5 — Les assertions
// ======================================================================
//
// Objectifs :
// - connaître les principales assertions de JUnit 5 ;
// - choisir l'assertion adaptée à une situation ;
// - distinguer égalité et identité ;
// - tester les exceptions ;
// - interpréter les échecs de tests.
//
// Pour chaque test :
// 1. Prédire le résultat AVANT de l'exécuter.
// 2. Compléter le code.
// 3. Si le test échoue, expliquer pourquoi.
// ======================================================================

class AssertionsTP {

    // ==================================================================
    // Classes utilitaires à tester
    // NE PAS MODIFIER
    // ==================================================================

    static class Calculatrice {

        int add(int a, int b) {
            return a + b;
        }

        int divide(int a, int b) {
            return a / b;
        }

        double moyenne(int a, int b) {
            return (a + b) / 2.0;
        }
    }

    static class Personne {

        private final String nom;
        private final int age;

        Personne(String nom, int age) {
            this.nom = nom;
            this.age = age;
        }

        String getNom() {
            return nom;
        }

        int getAge() {
            return age;
        }

        // equals volontairement NON redéfini
    }

    static class Point {

        final int x, y;

        Point(int x, int y) {
            this.x = x;
            this.y = y;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Point p
                    && p.x == x
                    && p.y == y;
        }

        @Override
        public int hashCode() {
            return 31 * x + y;
        }
    }

    // Classe utilisée pour l'étude des exceptions et de l'héritage

    static class MonException extends RuntimeException {
    }

    static void methodeAvecMonException() {
        throw new MonException();
    }

    // Classe utilisée pour l'exercice intégrateur

    static class Service {

        String rechercher(String id) {

            if (id == null)
                throw new IllegalArgumentException("id null");

            if (id.isEmpty())
                return null;

            if (id.equals("42"))
                return "Alice";

            return "Inconnu";
        }
    }

    private final Calculatrice calc = new Calculatrice();


    // ==================================================================
    // 1. Échec explicite
    // ==================================================================

    @Test
    void testFail() {

        // TODO :
        // Le test doit PASSER.
        //
        // Écrire un if qui appelle fail(...)
        // uniquement si calc.add(2, 3) != 5.

        fail("À compléter");
    }


    // ==================================================================
    // 2. Booléens
    // ==================================================================

    @Test
    void testBooleens() {

        List<String> vide = List.of();

        // TODO : assertTrue pour vérifier que la liste est vide.

        // TODO : assertFalse pour vérifier que
        // calc.add(1, 1) est différent de 3.

        // TODO : utiliser assertTrue avec un BooleanSupplier
        // pour vérifier que calc.add(2, 3) == 5.
    }


    // ==================================================================
    // 3. Null / non null
    // ==================================================================

    @Test
    void testNull() {

        Map<String, Integer> map = new HashMap<>();

        map.put("a", 1);

        // TODO : assertNotNull sur map.get("a")

        // TODO : assertNull sur map.get("absent")
    }


    // ==================================================================
    // 4. Égalité
    // ==================================================================

    @Test
    void testEgalite() {

        // TODO : vérifier que calc.add(2, 3) vaut 5.

        // TODO : vérifier que calc.add(2, 3) n'est pas égal à 6.

        // TODO : vérifier que 0.1 + 0.2 est approximativement égal
        // à 0.3 avec un delta.

        // TODO : vérifier que deux String ayant le même contenu
        // sont égales.
    }


    // ==================================================================
    // 5. equals : Personne contre Point
    // ==================================================================

    @Test
    void testEqualsNonRedefini() {

        Personne p1 = new Personne("Ali", 30);
        Personne p2 = new Personne("Ali", 30);

        Point q1 = new Point(2, 3);
        Point q2 = new Point(2, 3);

        // --------------------------------------------------------------
        // IMPORTANT :
        // Avant d'exécuter le test, prédire le résultat.
        // --------------------------------------------------------------

        // TODO :
        // Quelle assertion permet de montrer que p1 et p2
        // ne sont PAS considérés comme égaux ?

        // TODO :
        // Vérifier que q1 et q2 sont égaux.

        // TODO :
        // Vérifier que p1 et p2 ne sont pas le même objet.

        // TODO :
        // Vérifier que q1 et q2 ne sont pas le même objet.

        // Question :
        //
        // Pourquoi p1 et p2 ne sont-ils pas égaux alors qu'ils
        // contiennent les mêmes informations ?
        //
        // Pourquoi q1 et q2 sont-ils égaux ?
    }


    // ==================================================================
    // 6. Identité de référence
    // ==================================================================

    @Test
    void testIdentite() {

        Personne p = new Personne("Ali", 30);

        Personne meme = p;

        Personne autre = new Personne("Ali", 30);

        // TODO : assertSame(p, meme)

        // TODO : assertNotSame(p, autre)

        // Question :
        //
        // p et meme contiennent-ils deux objets différents ?
        //
        // p et autre ont-ils le même contenu ?
    }


    // ==================================================================
    // 7. Tableaux
    // ==================================================================

    @Test
    void testTableaux() {

        int[] obtenu = {1, 2, 3};

        // TODO :
        // assertArrayEquals avec le tableau attendu {1, 2, 3}

        double[] obtenuDouble = {0.1 + 0.2, 0.5};

        // TODO :
        // assertArrayEquals sur un tableau de doubles
        // avec un delta.
    }


    // ==================================================================
    // 8. Iterables
    // ==================================================================

    @Test
    void testIterables() {

        List<Integer> liste = List.of(1, 2, 3);

        // TODO :
        // assertIterableEquals avec une autre liste
        // contenant les mêmes éléments dans le même ordre.
     // TODO : 
        // Vérifier que deux listes contenant les mêmes éléments 
        // dans un ordre différent sont considérées comme égales, 
        // sans tenir compte de l'ordre.
    }


    // ==================================================================
    // 9. Comparaison de lignes
    // ==================================================================

    @Test
    void testLignes() {

        List<String> obtenues =
                List.of("ligne 1", "ligne 22", "fin");

        // TODO :
        // utiliser assertLinesMatch
        //
        // La liste attendue doit utiliser une expression régulière
        // pour la deuxième ligne.
        //
        // Exemple :
        //
        // "ligne \\d+"
    }


    // ==================================================================
    // 10. Type
    // ==================================================================

    @Test
    void testType() {

        Object o = "bonjour";

        // TODO :
        // String s = assertInstanceOf(String.class, o);

        // TODO :
        // vérifier ensuite que s contient 7 caractères.
    }


    // ==================================================================
    // 11. assertAll
    // ==================================================================

    @Test
    void testGroupement() {

        Personne p = new Personne("Ali", 30);

        // TODO :
        // utiliser assertAll("personne", ...)
        //
        // Vérifier :
        // - le nom
        // - l'âge

        // TODO :
        // modifier volontairement une valeur attendue
        // pour observer le comportement de assertAll.
        //
        // Que constatez-vous lorsque deux assertions échouent ?
        //
        // Puis remettre la bonne valeur.
    }


    // ==================================================================
    // 12. Exceptions : assertThrows
    // ==================================================================

    @Test
    void testExceptionSousType() {

        // TODO :
        // utiliser assertThrows pour vérifier que
        // calc.divide(1, 0) provoque une ArithmeticException.

        // TODO :
        // récupérer l'exception dans une variable :
        //
        // ArithmeticException e = ...
        //
        // puis vérifier son message.
    }


        @Test
    void testTimeout() {

        // TODO :
        // Vérifier que calc.add(1, 1) s'exécute
        // en moins d'une seconde.
    }


    @Test
    void testTimeoutPreemptively() {

        // TODO :
        // Utiliser assertTimeoutPreemptively
        // avec une durée de 500 ms.
        //
        // Le calcul peut être très simple.

        // Question :
        //
        // Quelle est la différence entre :
        //
        // assertTimeout(...)
        //
        // et
        //
        // assertTimeoutPreemptively(...) ?
    }

}
    