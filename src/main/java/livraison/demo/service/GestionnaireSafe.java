package livraison.demo.service;

import java.util.LinkedList;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicInteger;

import livraison.Colis;
import livraison.EtatColis;

/**
 * ======================= VERSION CORRECTE =======================
 * Même tampon que GestionnaireNonSafe, mais protégé selon le cours :
 *  - un MONITEUR (verrou privé + wait / notifyAll) pour la file ;
 *  - un AtomicInteger pour les identifiants ;
 *  - un SÉMAPHORE pour limiter le nombre de véhicules sur la route.
 */
public class GestionnaireSafe implements GestionnaireColis {

    /**
     * Verrou PRIVÉ et final : aucun code extérieur ne peut le prendre
     * (contrairement à "this" ou à une String littérale, partagée par toute la JVM),
     * donc personne ne peut bloquer notre tampon par erreur.
     */
    private final Object verrou = new Object();
    private final LinkedList<Colis> file = new LinkedList<>();
    private final int capacite;
    /** Modifié et lu uniquement sous le verrou : pas besoin de volatile. */
    private boolean ferme = false;

    /**
     * AtomicInteger : "lire + ajouter + écrire" en UNE opération indivisible
     * (instruction compare-and-swap du processeur). Deux threads ne peuvent
     * jamais obtenir le même numéro, et c'est plus léger qu'un verrou.
     */
    private final AtomicInteger prochainId = new AtomicInteger(0);

    /**
     * Sémaphore à compteur : au plus N véhicules en même temps.
     * "true" = équitable (FIFO), aucun livreur n'attend indéfiniment.
     */
    private final Semaphore vehicules;

    public GestionnaireSafe(int capacite, int nbVehicules) {
        this.capacite = capacite;
        this.vehicules = new Semaphore(nbVehicules, true);
    }

    @Override
    public int nouvelId() {
        return prochainId.incrementAndGet();
    }

    @Override
    public void enregistrer(Colis c) throws InterruptedException {
        synchronized (verrou) {
            // "while" et pas "if" : au réveil, un autre thread a pu remplir la file
            // avant nous (et Java autorise les réveils intempestifs).
            while (file.size() >= capacite && !ferme) {
                verrou.wait();                  // libère le verrou pendant l'attente
            }
            c.suivre(EtatColis.EN_ATTENTE, "Tampon (sécurisé)");
            file.addLast(c);
            // notifyAll et pas notify : producteurs et livreurs attendent sur le
            // même verrou ; notify pourrait réveiller un thread du mauvais type.
            verrou.notifyAll();
        }
    }

    /**
     * Tester "file vide ?" et retirer le colis se font sous le MÊME verrou :
     * aucun autre livreur ne peut s'intercaler, donc un colis n'est pris qu'une fois.
     * Bloc court : la livraison (longue) se fait ensuite, hors verrou.
     */
    @Override
    public Colis prendre() throws InterruptedException {
        synchronized (verrou) {
            while (file.isEmpty() && !ferme) {
                verrou.wait();
            }
            if (file.isEmpty()) {
                return null;                    // fermé et vide : le livreur peut s'arrêter
            }
            Colis c = file.removeFirst();
            c.suivre(EtatColis.EN_TRANSIT, "En route");
            verrou.notifyAll();                 // de la place s'est libérée pour les producteurs
            return c;
        }
    }

    /** Lecture sous le même verrou que les écritures : valeur cohérente et à jour. */
    @Override
    public int nbEnAttente() {
        synchronized (verrou) {
            return file.size();
        }
    }

    @Override
    public void prendreVehicule() throws InterruptedException {
        vehicules.acquire();                    // P : bloque si les N véhicules roulent
    }

    /** À appeler dans un finally : le véhicule est toujours rendu. */
    @Override
    public void rendreVehicule() {
        vehicules.release();                    // V
    }

    @Override
    public void fermer() {
        synchronized (verrou) {
            ferme = true;
            verrou.notifyAll();                 // les livreurs endormis re-testent et s'arrêtent
        }
    }

    @Override
    public boolean estFerme() {
        synchronized (verrou) {
            return ferme;
        }
    }

    @Override
    public String nom() {
        return "AVEC synchronisation";
    }
}
