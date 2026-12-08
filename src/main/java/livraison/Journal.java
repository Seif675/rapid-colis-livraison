package livraison;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * Journal des événements. Plusieurs threads écrivent en même temps :
 * la méthode log() est synchronized pour que les lignes ne se mélangent pas.
 * L'interface graphique récupère les nouvelles lignes avec extraireNouvelles().
 */
public class Journal {

    private final List<String> enAttente = new ArrayList<String>();
    private final SimpleDateFormat format = new SimpleDateFormat("HH:mm:ss.SSS");

    public synchronized void log(String message) {
        enAttente.add("[" + format.format(new Date()) + "] " + message);
    }

    /** Retourne les lignes ajoutées depuis le dernier appel et vide le tampon. */
    public synchronized List<String> extraireNouvelles() {
        List<String> copie = new ArrayList<String>(enAttente);
        enAttente.clear();
        return copie;
    }
}
