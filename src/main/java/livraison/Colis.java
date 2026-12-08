package livraison;

/**
 * Un colis : donnée partagée entre les threads utilisateurs et livreurs.
 * Les champs modifiés par un thread et lus par un autre (l'interface graphique)
 * sont "volatile" : chaque lecture voit la dernière valeur écrite.
 */
public class Colis {

    private final int id;
    private final String expediteur;
    private final String destination;
    private final double poids;

    private volatile EtatColis etat = EtatColis.ENREGISTRE;
    private volatile String localisation;
    private volatile String livreur = "-";

    public Colis(int id, String expediteur, String destination, double poids) {
        this.id = id;
        this.expediteur = expediteur;
        this.destination = destination;
        this.poids = poids;
        this.localisation = "Chez " + expediteur;
    }

    /** Change l'état et la localisation en même temps (traçabilité). */
    public void suivre(EtatColis etat, String localisation) {
        this.localisation = localisation;
        this.etat = etat;
    }

    public int getId() { return id; }
    /** Numéro de suivi au format des envois express (ex. RP000000012TN). */
    public String getNumeroSuivi() { return String.format("RP%09dTN", id); }
    public String getExpediteur() { return expediteur; }
    public String getDestination() { return destination; }
    public double getPoids() { return poids; }
    public EtatColis getEtat() { return etat; }
    public String getLocalisation() { return localisation; }
    public String getLivreur() { return livreur; }
    public void setLivreur(String livreur) { this.livreur = livreur; }

    @Override
    public String toString() {
        return getNumeroSuivi() + " (" + destination + ")";
    }
}
