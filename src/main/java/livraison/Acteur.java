package livraison;

/**
 * Classe de base des threads de la simulation (utilisateurs, livreurs, guichet).
 * Hérite de Thread et mémorise une description de ce que fait le thread,
 * affichée en direct dans l'interface.
 */
public abstract class Acteur extends Thread {

    private volatile String activite = "Prêt";
    private final String type;

    protected Acteur(String nom, String type) {
        super(nom);
        this.type = type;
        setDaemon(true);                            // ne bloque pas la fermeture de l'application
    }

    protected void setActivite(String activite) {
        this.activite = activite;
    }

    public String getActivite() {
        return activite;
    }

    public String getType() {
        return type;
    }

    /** État Java du thread traduit en français (NEW, RUNNABLE, WAITING...). */
    public String getEtatThread() {
        switch (getState()) {
            case NEW:           return "Nouveau";
            case RUNNABLE:      return "Actif";
            case BLOCKED:       return "Bloqué (verrou)";
            case WAITING:       return "En attente";
            case TIMED_WAITING: return "Endormi (sleep)";
            case TERMINATED:    return "Terminé";
            default:            return getState().toString();
        }
    }
}
