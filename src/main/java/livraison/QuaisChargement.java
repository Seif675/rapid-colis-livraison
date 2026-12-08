package livraison;

import java.util.concurrent.Semaphore;

/**
 * ====================== SÉMAPHORE (à compteur) ======================
 * L'entrepôt ne possède que N quais de chargement. Un livreur doit obtenir
 * un quai pour charger son camion. Le sémaphore est initialisé à N :
 *  - acquire() : prend un quai (bloque si les N quais sont occupés)
 *  - release() : libère le quai
 * Le paramètre "true" rend le sémaphore équitable (ordre FIFO, pas de famine).
 */
public class QuaisChargement {

    private final Semaphore semaphore;
    /** Qui occupe chaque quai (pour l'affichage). Protégé par synchronized. */
    private final String[] occupants;
    private final Journal journal;

    public QuaisChargement(int nbQuais, Journal journal) {
        this.semaphore = new Semaphore(nbQuais, true);
        this.occupants = new String[nbQuais];
        this.journal = journal;
    }

    /** Bloque tant qu'aucun quai n'est libre, puis retourne le numéro du quai obtenu. */
    public int occuperQuai(String nomLivreur) throws InterruptedException {
        if (semaphore.availablePermits() == 0) {
            journal.log(nomLivreur + " attend un quai libre (tous occupés)");
        }
        semaphore.acquire();                        // P(quais)
        return attribuerNumero(nomLivreur);
    }

    /** Libère le quai : V(quais). */
    public void libererQuai(int numero) {
        synchronized (occupants) {
            occupants[numero] = null;
        }
        semaphore.release();                        // V(quais)
    }

    /** Le sémaphore garantit qu'il reste au moins une case libre ici. */
    private int attribuerNumero(String nomLivreur) {
        synchronized (occupants) {
            for (int i = 0; i < occupants.length; i++) {
                if (occupants[i] == null) {
                    occupants[i] = nomLivreur;
                    return i;
                }
            }
        }
        throw new IllegalStateException("Aucun quai libre alors que le sémaphore l'a permis");
    }

    /** Copie de l'état des quais pour l'interface graphique. */
    public String[] getOccupants() {
        synchronized (occupants) {
            return occupants.clone();
        }
    }

    public int getQuaisLibres() {
        return semaphore.availablePermits();
    }

    public int getNombreQuais() {
        return occupants.length;
    }
}
