package livraison.demo.service;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import livraison.Colis;

/**
 * Détecteur de bugs INDÉPENDANT de la structure testée.
 * Il n'utilise que des outils thread-safe de java.util.concurrent, donc ses
 * mesures restent justes même quand le gestionnaire testé est faux.
 * Les colis sont suivis par OBJET (égalité d'identité), jamais par leur ID,
 * puisque l'ID lui-même peut être faux en mode non sécurisé.
 */
public class Verificateur {

    private final AtomicInteger enregistres = new AtomicInteger();
    private final AtomicInteger erreurs = new AtomicInteger();
    private final AtomicReference<String> derniereErreur = new AtomicReference<>("");

    /** Combien de fois chaque ID a été généré (merge = incrément atomique). */
    private final Map<Integer, Integer> idsGeneres = new ConcurrentHashMap<>();
    /** Colis réellement enregistrés. */
    private final Set<Colis> colisEnregistres = ConcurrentHashMap.newKeySet();
    /** Nombre de livraisons par colis. */
    private final Map<Colis, AtomicInteger> livraisons = new ConcurrentHashMap<>();

    private final AtomicInteger vehiculesEnRoute = new AtomicInteger();
    private final AtomicInteger vehiculesMax = new AtomicInteger();

    public void idGenere(int id) {
        idsGeneres.merge(id, 1, Integer::sum);
    }

    public void enregistre(Colis c) {
        colisEnregistres.add(c);
        enregistres.incrementAndGet();
    }

    public void livre(Colis c) {
        livraisons.computeIfAbsent(c, k -> new AtomicInteger()).incrementAndGet();
    }

    public void erreur(Throwable t) {
        erreurs.incrementAndGet();
        derniereErreur.set(t.getClass().getSimpleName()
                + (t.getMessage() == null ? "" : " : " + t.getMessage()));
    }

    public void erreur(String message) {
        erreurs.incrementAndGet();
        derniereErreur.set(message);
    }

    public void departVehicule() {
        int n = vehiculesEnRoute.incrementAndGet();
        vehiculesMax.accumulateAndGet(n, Math::max);
    }

    public void retourVehicule() {
        vehiculesEnRoute.decrementAndGet();
    }

    /**
     * Photographie des compteurs.
     * @param termine vrai quand la démo est finie : tout colis non livré est alors PERDU
     *                (pendant la démo, il est simplement "en attente").
     */
    public Mesure mesurer(boolean termine) {
        int doublonsId = 0;
        for (int n : idsGeneres.values()) {
            doublonsId += n - 1;                       // un ID vu 3 fois = 2 doublons
        }
        int livresDistincts = 0;
        int livres2fois = 0;
        for (AtomicInteger n : livraisons.values()) {
            livresDistincts++;
            if (n.get() > 1) {
                livres2fois++;
            }
        }
        int nbEnregistres = enregistres.get();
        int nonLivres = Math.max(0, nbEnregistres - livresDistincts);
        int enAttente = termine ? 0 : nonLivres;
        int perdus = termine ? nonLivres : 0;
        return new Mesure(nbEnregistres, livresDistincts, enAttente, doublonsId, livres2fois,
                perdus, erreurs.get(), vehiculesMax.get(), derniereErreur.get(), termine);
    }
}
