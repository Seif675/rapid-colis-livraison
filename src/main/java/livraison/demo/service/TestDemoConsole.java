package livraison.demo.service;

/**
 * Scénario de test en console (sans interface) :
 *   java -cp RapidColis.jar livraison.demo.service.TestDemoConsole [nbExecutions]
 * Affiche le nombre d'exécutions fausses dans chaque mode.
 */
public class TestDemoConsole {

    public static void main(String[] args) throws InterruptedException {
        int n = args.length > 0 ? Integer.parseInt(args[0]) : 20;
        for (boolean securise : new boolean[] { false, true }) {
            int fausses = 0;
            Mesure exemple = null;
            for (int i = 0; i < n; i++) {
                ScenarioDemo s = new ScenarioDemo(securise, 4, 50, 3, 2);
                s.demarrer();
                Mesure m = s.attendreFin(10_000);
                if (m.estFausse()) {
                    fausses++;
                    if (exemple == null) exemple = m;
                }
            }
            System.out.printf("%-22s : %d / %d exécutions fausses%n", s(securise), fausses, n);
            if (exemple != null) {
                System.out.printf("   exemple : enregistrés=%d livrés=%d doublonsID=%d livrés2fois=%d perdus=%d erreurs=%d%n",
                        exemple.enregistres(), exemple.livres(), exemple.doublonsId(),
                        exemple.livres2fois(), exemple.perdus(), exemple.erreurs());
            }
        }
    }

    private static String s(boolean securise) {
        return securise ? "AVEC synchronisation" : "SANS synchronisation";
    }
}
