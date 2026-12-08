package livraison;

/**
 * ====================== MONITEUR (pause / reprise) ======================
 * Permet de mettre tous les threads en pause depuis l'interface.
 * Chaque thread appelle attendreSiPause() régulièrement : si la simulation
 * est en pause, il s'endort avec wait() jusqu'à ce que reprendre()
 * le réveille avec notifyAll().
 */
public class ControleSimulation {

    private boolean enPause = false;
    /** Facteur de vitesse : 1.0 = normal, 2.0 = deux fois plus rapide. Lu par tous les threads. */
    private volatile double vitesse = 1.0;

    public synchronized void attendreSiPause() throws InterruptedException {
        while (enPause) {
            wait();
        }
    }

    public synchronized void pause() {
        enPause = true;
    }

    public synchronized void reprendre() {
        enPause = false;
        notifyAll();                                // réveille tous les threads en pause
    }

    public synchronized boolean estEnPause() {
        return enPause;
    }

    public void setVitesse(double vitesse) {
        this.vitesse = vitesse;
    }

    /**
     * Simule une durée de travail (en ms à vitesse normale) en vérifiant
     * la pause par petites tranches, pour que la pause soit quasi immédiate.
     */
    public void travailler(long dureeMs) throws InterruptedException {
        long restant = (long) (dureeMs / vitesse);
        while (restant > 0) {
            attendreSiPause();
            long tranche = Math.min(restant, 50);
            Thread.sleep(tranche);
            restant -= tranche;
        }
        attendreSiPause();
    }
}
