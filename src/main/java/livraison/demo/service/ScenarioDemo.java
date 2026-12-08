package livraison.demo.service;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import livraison.Colis;
import livraison.EtatColis;

/**
 * Lance une démonstration : U utilisateurs x C colis, L livreurs, sur un
 * gestionnaire SÛR ou NON SÛR. Les deux modes exécutent exactement le même code ;
 * seule l'implémentation du tampon change.
 */
public class ScenarioDemo {

    private static final String[] VILLES = { "Tunis", "Sfax", "Sousse", "Nabeul", "Bizerte", "Gabès" };

    private final GestionnaireColis gestionnaire;
    private final Verificateur verificateur = new Verificateur();
    private final List<Thread> utilisateurs = new ArrayList<>();
    private final List<Thread> livreurs = new ArrayList<>();

    /**
     * volatile : quand le thread JavaFX passe "actif" à false, les threads de
     * la démo voient la nouvelle valeur immédiatement (sans volatile, chacun
     * pourrait garder une copie en cache et ne jamais s'arrêter).
     */
    private volatile boolean actif = true;

    public ScenarioDemo(boolean securise, int nbUtilisateurs, int colisParUtilisateur,
                        int nbLivreurs, int nbVehicules) {
        this.gestionnaire = securise
                ? new GestionnaireSafe(10, nbVehicules)
                : new GestionnaireNonSafe();
        for (int u = 1; u <= nbUtilisateurs; u++) {
            String nom = "U" + u;
            utilisateurs.add(new Thread(() -> produire(nom, colisParUtilisateur), "Demo-Utilisateur-" + u));
        }
        for (int l = 1; l <= nbLivreurs; l++) {
            livreurs.add(new Thread(this::livrer, "Demo-Livreur-" + l));
        }
        for (Thread t : tousLesThreads()) {
            t.setDaemon(true);
        }
    }

    public void demarrer() {
        for (Thread t : tousLesThreads()) {
            t.start();
        }
    }

    /**
     * Attend la fin normale de la démo (join avec délai maximum).
     * Si un thread est encore vivant après le délai, c'est un blocage :
     * on le compte comme erreur et on arrête tout proprement.
     */
    public Mesure attendreFin(long delaiMaxMs) throws InterruptedException {
        long limite = System.currentTimeMillis() + delaiMaxMs;
        for (Thread t : utilisateurs) {
            t.join(Math.max(1, limite - System.currentTimeMillis()));
        }
        gestionnaire.fermer();                  // plus de nouveaux colis : les livreurs finissent la file
        for (Thread t : livreurs) {
            t.join(Math.max(1, limite - System.currentTimeMillis()));
        }
        for (Thread t : tousLesThreads()) {
            if (t.isAlive()) {
                verificateur.erreur("Blocage : " + t.getName() + " ne s'est pas terminé");
                arreter();
                break;
            }
        }
        return verificateur.mesurer(true);
    }

    /** Arrêt propre : drapeau volatile + interrupt() + join() (jamais Thread.stop()). */
    public void arreter() throws InterruptedException {
        actif = false;
        gestionnaire.fermer();
        for (Thread t : tousLesThreads()) {
            t.interrupt();
        }
        for (Thread t : tousLesThreads()) {
            t.join(500);
        }
    }

    public Mesure mesurer() {
        return verificateur.mesurer(false);
    }

    public String nomMode() {
        return gestionnaire.nom();
    }

    // ------------------------------------------------------------------

    private void produire(String nom, int nbColis) {
        Random hasard = new Random();
        for (int i = 0; i < nbColis && actif; i++) {
            try {
                int id = gestionnaire.nouvelId();
                verificateur.idGenere(id);
                Colis c = new Colis(id, nom, VILLES[hasard.nextInt(VILLES.length)], 1.0);
                verificateur.enregistre(c);
                gestionnaire.enregistrer(c);
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                // En mode non sécurisé, ArrayList peut lever une exception :
                // on la compte au lieu de faire planter l'application.
                verificateur.erreur(e);
            }
        }
    }

    private void livrer() {
        while (actif) {
            try {
                Colis c = gestionnaire.prendre();
                if (c == null) {
                    if (gestionnaire.estFerme() && gestionnaire.nbEnAttente() == 0) {
                        return;                 // plus rien à livrer
                    }
                    Thread.sleep(1);            // mode non sécurisé : rien trouvé pour l'instant
                    continue;
                }
                gestionnaire.prendreVehicule();
                verificateur.departVehicule();
                try {
                    Thread.sleep(1);            // trajet (hors de tout verrou)
                    c.suivre(EtatColis.LIVRE, "Livré à " + c.getDestination());
                    verificateur.livre(c);
                } finally {
                    verificateur.retourVehicule();
                    gestionnaire.rendreVehicule();   // toujours rendu, même si interrompu
                }
            } catch (InterruptedException e) {
                return;
            } catch (RuntimeException e) {
                verificateur.erreur(e);
            }
        }
    }

    private List<Thread> tousLesThreads() {
        List<Thread> tous = new ArrayList<>(utilisateurs);
        tous.addAll(livreurs);
        return tous;
    }
}
