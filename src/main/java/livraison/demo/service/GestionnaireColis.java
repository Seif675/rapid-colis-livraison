package livraison.demo.service;

import livraison.Colis;

/**
 * Contrat commun aux deux implémentations du tampon de colis.
 * Le scénario de démonstration ne connaît que cette interface : on peut donc
 * comparer exactement le même programme SANS et AVEC synchronisation.
 */
public interface GestionnaireColis {

    /** Donne un nouvel identifiant de colis (doit être unique). */
    int nouvelId();

    /** Dépose un colis dans le tampon (état EN_ATTENTE). */
    void enregistrer(Colis c) throws InterruptedException;

    /**
     * Prend un colis EN_ATTENTE et le passe EN_TRANSIT.
     * Retourne null s'il n'y a rien à prendre pour l'instant
     * (ou plus jamais, si le gestionnaire est fermé et vide).
     */
    Colis prendre() throws InterruptedException;

    /** Nombre de colis encore EN_ATTENTE dans le tampon. */
    int nbEnAttente();

    /** Réserve un véhicule avant une livraison. */
    void prendreVehicule() throws InterruptedException;

    /** Rend le véhicule après la livraison. */
    void rendreVehicule();

    /** Plus aucun colis ne sera enregistré : réveille les livreurs pour qu'ils finissent. */
    void fermer();

    boolean estFerme();

    /** Nom affiché dans l'interface. */
    String nom();
}
