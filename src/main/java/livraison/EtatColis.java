package livraison;

/**
 * Les différents états par lesquels passe un colis.
 * La couleur (format CSS) est utilisée par l'interface JavaFX.
 */
public enum EtatColis {
    ENREGISTRE("Enregistré", "#bdc3c7"),
    EN_ATTENTE("En attente", "#f9ca24"),
    EN_CHARGEMENT("En chargement", "#f0932b"),
    EN_TRANSIT("En transit", "#4a90e2"),
    LIVRE("Livré", "#2ecc71");

    private final String libelle;
    private final String couleur;

    EtatColis(String libelle, String couleur) {
        this.libelle = libelle;
        this.couleur = couleur;
    }

    public String getCouleur() {
        return couleur;
    }

    @Override
    public String toString() {
        return libelle;
    }
}
