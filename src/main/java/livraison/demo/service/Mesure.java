package livraison.demo.service;

/**
 * Résultat d'une mesure du Verificateur (objet immuable : on peut le passer
 * sans risque du thread de démo au thread JavaFX).
 * Invariant attendu : enregistres = livres + enAttente + perdus.
 */
public record Mesure(int enregistres, int livres, int enAttente, int doublonsId,
                     int livres2fois, int perdus, int erreurs, int vehiculesMax,
                     String derniereErreur, boolean termine) {

    /** Une exécution est fausse s'il y a au moins un doublon, une perte ou une erreur. */
    public boolean estFausse() {
        return doublonsId > 0 || livres2fois > 0 || perdus > 0 || erreurs > 0;
    }

    /** Aucun colis perdu ni livré deux fois : enregistrés = livrés + en attente. */
    public boolean invariantRespecte() {
        return perdus == 0 && livres2fois == 0 && enregistres == livres + enAttente;
    }
}
