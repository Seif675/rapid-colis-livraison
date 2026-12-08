package livraison;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Crée les objets partagés (entrepôt, quais, statistiques...) et les threads,
 * puis les démarre. C'est le point de contact entre l'interface et la simulation.
 */
public class Simulation {

    private final Journal journal = new Journal();
    private final ControleSimulation controle = new ControleSimulation();
    private final Statistiques statistiques = new Statistiques();
    private final Entrepot entrepot;
    private final QuaisChargement quais;

    /** Registre de tous les colis : liste synchronisée car plusieurs threads y ajoutent en même temps. */
    private final List<Colis> registre = Collections.synchronizedList(new ArrayList<>());
    /** Tous les threads lancés (utilisateurs, livreurs, guichet). */
    private final List<Acteur> acteurs = Collections.synchronizedList(new ArrayList<>());
    /** Numéros de colis uniques même si deux threads enregistrent au même instant. */
    private final AtomicInteger compteurId = new AtomicInteger(0);
    private final AtomicInteger compteurGuichet = new AtomicInteger(0);
    private final int capaciteCamion;
    private volatile boolean arretee = false;

    public Simulation(int nbUtilisateurs, int colisParUtilisateur, int nbLivreurs,
                      int capaciteCamion, int capaciteEntrepot, int nbQuais) {
        this.capaciteCamion = capaciteCamion;
        entrepot = new Entrepot(capaciteEntrepot, journal);
        quais = new QuaisChargement(nbQuais, journal);
        for (int i = 1; i <= nbUtilisateurs; i++) {
            acteurs.add(new Utilisateur("Utilisateur-" + i, colisParUtilisateur, this));
        }
        for (int i = 1; i <= nbLivreurs; i++) {
            acteurs.add(new Livreur("Livreur-" + i, capaciteCamion, this));
        }
    }

    public void demarrer() {
        journal.log("=== Démarrage : " + acteurs.size() + " threads ===");
        for (Acteur a : getActeurs()) {
            a.start();
        }
    }

    /** Arrête tous les threads en les interrompant. */
    public void arreter() {
        arretee = true;
        controle.reprendre();               // réveille les threads en pause pour qu'ils voient l'interruption
        for (Acteur a : getActeurs()) {
            a.interrupt();
        }
        journal.log("=== Simulation arrêtée ===");
    }

    /**
     * Enregistre un nouveau colis. Appelée en même temps par plusieurs threads :
     * l'identifiant vient d'un AtomicInteger et le registre est une liste synchronisée.
     */
    public Colis enregistrerColis(String expediteur, String destination, double poids) throws InterruptedException {
        Colis c = new Colis(compteurId.incrementAndGet(), expediteur, destination, poids);
        registre.add(c);
        statistiques.colisEnregistre();
        journal.log(expediteur + " enregistre " + c + ", " + poids + " kg");
        return c;
    }

    /**
     * Enregistrement manuel depuis l'interface : un thread "Guichet" est créé
     * pour ne jamais bloquer l'interface si l'entrepôt est plein.
     */
    public void enregistrerDepuisGuichet(String expediteur, String destination, double poids) {
        if (arretee) {
            return;
        }
        Acteur guichet = new Acteur("Guichet-" + compteurGuichet.incrementAndGet(), "Guichet") {
            @Override
            public void run() {
                try {
                    setActivite("Enregistre un colis pour " + expediteur);
                    Colis c = enregistrerColis(expediteur, destination, poids);
                    setActivite("Dépose " + c + " à l'entrepôt");
                    entrepot.deposer(c, getName());
                    setActivite("Terminé");
                } catch (InterruptedException e) {
                    setActivite("Arrêté");
                }
            }
        };
        acteurs.add(guichet);
        guichet.start();
    }

    /** Copie du registre pour l'affichage (on copie sous le verrou de la liste). */
    public List<Colis> getColis() {
        synchronized (registre) {
            return new ArrayList<>(registre);
        }
    }

    public List<Acteur> getActeurs() {
        synchronized (acteurs) {
            return new ArrayList<>(acteurs);
        }
    }

    /** Vrai quand tous les utilisateurs ont fini et que chaque colis est livré. */
    public boolean toutEstLivre() {
        for (Acteur a : getActeurs()) {
            if (!(a instanceof Livreur) && a.isAlive()) {
                return false;
            }
        }
        for (Colis c : getColis()) {
            if (c.getEtat() != EtatColis.LIVRE) {
                return false;
            }
        }
        return !getColis().isEmpty();
    }

    public int getCapaciteCamion() { return capaciteCamion; }
    public Journal getJournal() { return journal; }
    public ControleSimulation getControle() { return controle; }
    public Statistiques getStatistiques() { return statistiques; }
    public Entrepot getEntrepot() { return entrepot; }
    public QuaisChargement getQuais() { return quais; }
}
