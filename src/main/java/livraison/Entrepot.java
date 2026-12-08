package livraison;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;

/**
 * ============================ MONITEUR ============================
 * L'entrepôt est un tampon de taille limitée (producteurs / consommateurs) :
 *  - les utilisateurs (producteurs) y déposent les colis enregistrés ;
 *  - les livreurs (consommateurs) y récupèrent des colis à livrer.
 *
 * Toutes les méthodes sont "synchronized" : un seul thread à la fois peut
 * modifier la file -> exclusion mutuelle grâce au verrou intrinsèque de l'objet.
 * Les conditions "entrepôt plein" et "entrepôt vide" sont gérées avec
 * wait() (s'endormir en libérant le verrou) et notifyAll() (réveiller les autres).
 */
public class Entrepot {

    private final LinkedList<Colis> file = new LinkedList<>();
    private final int capacite;
    private final Journal journal;

    public Entrepot(int capacite, Journal journal) {
        this.capacite = capacite;
        this.journal = journal;
    }

    /**
     * Déposer un colis. Si l'entrepôt est plein, l'utilisateur attend
     * jusqu'à ce qu'un livreur libère de la place.
     */
    public synchronized void deposer(Colis colis, String qui) throws InterruptedException {
        while (file.size() >= capacite) {               // "while" et pas "if" : on re-teste après chaque réveil
            journal.log(qui + " attend : entrepôt plein (" + capacite + "/" + capacite + ")");
            wait();
        }
        file.addLast(colis);
        colis.suivre(EtatColis.EN_ATTENTE, "Centre de tri (entrepôt)");
        journal.log(qui + " dépose " + colis + " -> entrepôt " + file.size() + "/" + capacite);
        notifyAll();                                    // réveille les livreurs qui attendaient des colis
    }

    /**
     * Retirer jusqu'à "max" colis. Si l'entrepôt est vide, le livreur attend.
     */
    public synchronized List<Colis> retirer(int max, String nomLivreur) throws InterruptedException {
        while (file.isEmpty()) {
            wait();
        }
        List<Colis> lot = new ArrayList<>();
        while (!file.isEmpty() && lot.size() < max) {
            Colis c = file.removeFirst();
            c.setLivreur(nomLivreur);
            lot.add(c);
        }
        journal.log(nomLivreur + " récupère " + lot.size() + " colis -> entrepôt " + file.size() + "/" + capacite);
        notifyAll();                                    // réveille les utilisateurs bloqués (de la place s'est libérée)
        return lot;
    }

    public synchronized int getNombreColis() {
        return file.size();
    }

    public int getCapacite() {
        return capacite;
    }
}
