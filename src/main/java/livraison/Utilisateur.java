package livraison;

import java.util.Random;

/**
 * ======================= THREAD PRODUCTEUR =======================
 * Un utilisateur enregistre des colis puis les dépose à l'entrepôt.
 * Plusieurs utilisateurs s'exécutent en même temps, chacun dans son thread :
 * c'est "l'enregistrement concurrent" demandé dans l'énoncé.
 */
public class Utilisateur extends Acteur {

    public static final String[] VILLES = {
        "Tunis", "Sfax", "Sousse", "Nabeul", "Bizerte", "Gabès",
        "Monastir", "Kairouan", "Gafsa", "Djerba", "Mahdia", "Béja"
    };

    private final Simulation simulation;
    private final int nbColis;
    private final Random hasard = new Random();

    public Utilisateur(String nom, int nbColis, Simulation simulation) {
        super(nom, "Utilisateur");
        this.nbColis = nbColis;
        this.simulation = simulation;
    }

    @Override
    public void run() {
        ControleSimulation controle = simulation.getControle();
        try {
            for (int i = 1; i <= nbColis; i++) {
                setActivite("Prépare un colis (" + i + "/" + nbColis + ")");
                controle.travailler(400 + hasard.nextInt(900));

                double poids = Math.round((0.5 + hasard.nextDouble() * 19.5) * 10) / 10.0;
                String ville = VILLES[hasard.nextInt(VILLES.length)];
                Colis colis = simulation.enregistrerColis(getName(), ville, poids);

                setActivite("Dépose " + colis + " à l'entrepôt");
                simulation.getEntrepot().deposer(colis, getName());   // bloque si l'entrepôt est plein
            }
            setActivite("Terminé : " + nbColis + " colis enregistrés");
            simulation.getJournal().log(getName() + " a terminé (" + nbColis + " colis)");
        } catch (InterruptedException e) {
            setActivite("Arrêté");
        }
    }
}
