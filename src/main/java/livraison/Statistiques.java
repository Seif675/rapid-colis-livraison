package livraison;

import java.util.concurrent.Semaphore;

/**
 * ===================== SÉMAPHORE BINAIRE (mutex) =====================
 * Compteurs partagés modifiés par tous les threads. Un sémaphore initialisé
 * à 1 sert de verrou : un seul thread à la fois dans la section critique.
 * Sans lui, "compteur++" (lire / ajouter / écrire) pourrait perdre des
 * mises à jour quand deux threads l'exécutent en même temps (condition de course).
 */
public class Statistiques {

    private final Semaphore mutex = new Semaphore(1);

    private int colisEnregistres;
    private int colisLivres;
    private int tournees;
    private double poidsLivre;

    public void colisEnregistre() throws InterruptedException {
        mutex.acquire();                    // P(mutex)
        try {
            colisEnregistres++;             // section critique
        } finally {
            mutex.release();                // V(mutex)
        }
    }

    public void colisLivre(double poids) throws InterruptedException {
        mutex.acquire();
        try {
            colisLivres++;
            poidsLivre += poids;
        } finally {
            mutex.release();
        }
    }

    public void tourneeTerminee() throws InterruptedException {
        mutex.acquire();
        try {
            tournees++;
        } finally {
            mutex.release();
        }
    }

    /** Lecture cohérente de tous les compteurs d'un coup (pour l'affichage). */
    public double[] instantane() {
        mutex.acquireUninterruptibly();
        try {
            return new double[] { colisEnregistres, colisLivres, tournees, poidsLivre };
        } finally {
            mutex.release();
        }
    }
}
