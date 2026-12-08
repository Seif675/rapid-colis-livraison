package livraison.demo.service;

import java.util.ArrayList;
import java.util.List;

import livraison.Colis;
import livraison.EtatColis;

/**
 * ===================== VERSION VOLONTAIREMENT FAUSSE =====================
 * Aucun verrou, aucune attente : c'est ce qu'on obtient quand on oublie la
 * synchronisation. Des pauses de 1 ms sont placées exactement entre la
 * vérification et l'écriture, pour élargir la "fenêtre de concurrence" et
 * rendre les bugs visibles à chaque exécution (au lieu d'une fois sur mille).
 *
 * NE PAS UTILISER COMME MODÈLE : cette classe sert uniquement à la démonstration.
 */
public class GestionnaireNonSafe implements GestionnaireColis {

    /** ArrayList n'est pas thread-safe : des ajouts simultanés peuvent s'écraser. */
    private final List<Colis> file = new ArrayList<>();
    /** Ni volatile ni atomique : chaque thread peut lire une valeur périmée. */
    private int prochainId = 0;
    private boolean ferme = false;

    /**
     * BUG 1 : "prochainId++" découpé en lire / ajouter / écrire.
     * Deux utilisateurs lisent la même valeur pendant la pause : même ID.
     */
    @Override
    public int nouvelId() {
        int lu = prochainId;            // 1. lire
        pause();                        //    fenêtre de concurrence
        prochainId = lu + 1;            // 2. ajouter et 3. écrire
        return lu + 1;
    }

    /** BUG 2 : ajout concurrent dans une ArrayList (éléments écrasés, exceptions possibles). */
    @Override
    public void enregistrer(Colis c) {
        c.suivre(EtatColis.EN_ATTENTE, "Tampon (non sécurisé)");
        file.add(c);
    }

    /**
     * BUG 3 : "tester puis agir" non atomique.
     * Deux livreurs voient le même colis EN_ATTENTE pendant la pause,
     * le passent tous les deux EN_TRANSIT : il sera livré deux fois.
     */
    @Override
    public Colis prendre() {
        for (int i = 0; i < file.size(); i++) {
            Colis c = file.get(i);
            if (c != null && c.getEtat() == EtatColis.EN_ATTENTE) {   // 1. tester
                pause();                                              //    fenêtre de concurrence
                c.suivre(EtatColis.EN_TRANSIT, "En route");           // 2. agir
                file.remove(c);
                return c;
            }
        }
        return null;
    }

    @Override
    public int nbEnAttente() {
        int n = 0;
        for (int i = 0; i < file.size(); i++) {
            Colis c = file.get(i);
            if (c != null && c.getEtat() == EtatColis.EN_ATTENTE) {
                n++;
            }
        }
        return n;
    }

    /** Aucune limite : tous les livreurs roulent en même temps. */
    @Override
    public void prendreVehicule() { }

    @Override
    public void rendreVehicule() { }

    @Override
    public void fermer() {
        ferme = true;
    }

    @Override
    public boolean estFerme() {
        return ferme;
    }

    @Override
    public String nom() {
        return "SANS synchronisation";
    }

    private static void pause() {
        try {
            Thread.sleep(1);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
