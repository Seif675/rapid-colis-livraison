package livraison;

import java.util.List;
import java.util.Random;

/**
 * ======================= THREAD CONSOMMATEUR =======================
 * Cycle d'un livreur :
 *  1. récupérer un lot de colis à l'entrepôt   (MONITEUR, attend si vide) ;
 *  2. obtenir un quai de chargement             (SÉMAPHORE, attend si tous occupés) ;
 *  3. charger le camion puis libérer le quai ;
 *  4. livrer les colis un par un et les marquer "Livré".
 * Le livreur travaille jusqu'à l'arrêt de la simulation (interruption).
 */
public class Livreur extends Acteur {

    private final Simulation simulation;
    private final int capaciteCamion;
    private final Random hasard = new Random();

    public Livreur(String nom, int capaciteCamion, Simulation simulation) {
        super(nom, "Livreur");
        this.capaciteCamion = capaciteCamion;
        this.simulation = simulation;
    }

    @Override
    public void run() {
        ControleSimulation controle = simulation.getControle();
        Entrepot entrepot = simulation.getEntrepot();
        QuaisChargement quais = simulation.getQuais();
        Journal journal = simulation.getJournal();
        try {
            while (!isInterrupted()) {
                controle.attendreSiPause();

                // 1. Récupérer des colis (MONITEUR)
                setActivite("Attend des colis à l'entrepôt");
                List<Colis> lot = entrepot.retirer(capaciteCamion, getName());

                // 2. Obtenir un quai (SÉMAPHORE)
                setActivite("Attend un quai de chargement");
                int quai = quais.occuperQuai(getName());
                try {
                    // 3. Charger le camion
                    setActivite("Charge " + lot.size() + " colis au quai " + (quai + 1));
                    journal.log(getName() + " charge " + lot.size() + " colis au quai " + (quai + 1));
                    for (Colis c : lot) {
                        c.suivre(EtatColis.EN_CHARGEMENT, "Quai " + (quai + 1));
                    }
                    controle.travailler(600 + 300L * lot.size());
                } finally {
                    quais.libererQuai(quai);            // toujours libérer, même si le thread est interrompu
                }
                journal.log(getName() + " libère le quai " + (quai + 1) + " et part en tournée");

                // 4. Livrer
                for (Colis c : lot) {
                    c.suivre(EtatColis.EN_TRANSIT, "Camion de " + getName());
                }
                for (Colis c : lot) {
                    setActivite("Livre " + c);
                    c.suivre(EtatColis.EN_TRANSIT, "En route vers " + c.getDestination());
                    controle.travailler(700 + hasard.nextInt(1200));
                    c.suivre(EtatColis.LIVRE, "Livré à " + c.getDestination());
                    simulation.getStatistiques().colisLivre(c.getPoids());
                    journal.log(getName() + " a livré " + c + " (expéditeur : " + c.getExpediteur() + ")");
                }
                simulation.getStatistiques().tourneeTerminee();

                setActivite("Retour à l'entrepôt");
                controle.travailler(500);
            }
        } catch (InterruptedException e) {
            // arrêt demandé par l'utilisateur
        }
        setActivite("Arrêté");
    }
}
