package livraison.demo.ui;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ToggleButton;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import livraison.demo.service.Mesure;
import livraison.demo.service.ScenarioDemo;

/**
 * Panneau "Mode démonstration" : prouve par la mesure pourquoi la
 * synchronisation est nécessaire.
 *
 * Règle JavaFX : seuls les appels faits sur le thread JavaFX touchent les
 * composants. Les threads de démo et le thread de rafraîchissement passent
 * TOUJOURS par Platform.runLater(...). L'interface ne se fige jamais car tout
 * le travail long tourne dans des threads de fond.
 */
public class PanneauDemo extends VBox {

    private static final int UTILISATEURS = 4;
    private static final int COLIS_PAR_UTILISATEUR = 50;
    private static final int LIVREURS = 3;
    private static final int VEHICULES = 2;
    private static final long DELAI_MAX_MS = 10_000;

    private final ToggleButton tgMode = new ToggleButton();
    private final Button btLancer = new Button("Lancer la démo");
    private final Button btReinit = new Button("Réinitialiser");
    private final Button btTest100 = new Button("Test x100");

    private final Label lbEnregistres = new Label("0");
    private final Label lbLivres = new Label("0");
    private final Label lbEnAttente = new Label("0");
    private final Label lbDoublons = new Label("0");
    private final Label lbLivres2 = new Label("0");
    private final Label lbPerdus = new Label("0");
    private final Label lbErreurs = new Label("0");
    private final Label lbVehicules = new Label("0");
    private final Label lbInvariant = new Label("Invariant : en attente d'une démo");
    private final Label lbDetail = new Label(" ");
    private final Label lbEtat = new Label("Choisissez un mode puis cliquez sur « Lancer la démo ».");

    private final ProgressBar pbTest = new ProgressBar(0);
    private final Label lbResultSans = new Label("SANS synchronisation : - / 100 exécutions fausses");
    private final Label lbResultAvec = new Label("AVEC synchronisation : - / 100 exécutions fausses");

    /** Un seul thread de fond pour relire les compteurs toutes les 100 ms. */
    private final ScheduledExecutorService rafraichisseur = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "Demo-Rafraichissement");
        t.setDaemon(true);
        return t;
    });
    private ScheduledFuture<?> tacheRafraichir;

    /** Scénario en cours, lu par plusieurs threads : volatile. */
    private volatile ScenarioDemo scenario;
    /** Thread de fond qui exécute la démo ou le test x100. */
    private Thread travail;

    public PanneauDemo() {
        setSpacing(14);
        setPadding(new Insets(16));
        setStyle("-fx-font-family: 'Segoe UI', 'Arial'; -fx-font-size: 13px; -fx-background-color: #f4f6f9;");

        Label titre = new Label("Mode démonstration : pourquoi la synchronisation est nécessaire");
        titre.setStyle("-fx-font-size: 18px; -fx-font-weight: bold; -fx-text-fill: #1e3c72;");
        Label sousTitre = new Label(UTILISATEURS + " utilisateurs x " + COLIS_PAR_UTILISATEUR + " colis, "
                + LIVREURS + " livreurs, " + VEHICULES + " véhicules. Même code, seul le tampon change.");
        sousTitre.setStyle("-fx-text-fill: #4a5568;");

        tgMode.setPrefWidth(230);
        tgMode.setOnAction(e -> majMode());
        majMode();
        btLancer.setStyle("-fx-base: #27ae60; -fx-font-weight: bold;");
        btTest100.setStyle("-fx-base: #2a5298; -fx-font-weight: bold;");
        btLancer.setOnAction(e -> lancerDemo());
        btReinit.setOnAction(e -> reinitialiser());
        btTest100.setOnAction(e -> lancerTest100());
        HBox commandes = new HBox(10, new Label("Mode :"), tgMode, btLancer, btReinit, btTest100);
        commandes.setAlignment(Pos.CENTER_LEFT);

        GridPane grille = new GridPane();
        grille.setHgap(12);
        grille.setVgap(12);
        String[] titres = { "Enregistrés", "Livrés", "En attente", "Doublons d'ID",
                            "Livrés 2 fois", "Perdus", "Erreurs", "Véhicules max / " + VEHICULES };
        Label[] valeurs = { lbEnregistres, lbLivres, lbEnAttente, lbDoublons, lbLivres2, lbPerdus, lbErreurs, lbVehicules };
        for (int i = 0; i < valeurs.length; i++) {
            valeurs[i].setStyle(styleValeur("#2c3e50"));
            Label t = new Label(titres[i]);
            t.setStyle("-fx-text-fill: #4a5568;");
            VBox carte = new VBox(2, valeurs[i], t);
            carte.setPadding(new Insets(8, 14, 8, 14));
            carte.setPrefWidth(175);
            carte.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-border-color: #dde3ea; -fx-border-radius: 8;");
            grille.add(carte, i % 4, i / 4);
        }

        lbInvariant.setMaxWidth(Double.MAX_VALUE);
        lbInvariant.setWrapText(true);
        lbDetail.setWrapText(true);
        lbInvariant.setPadding(new Insets(10));
        lbInvariant.setStyle(styleVoyant("#95a5a6"));
        lbDetail.setStyle("-fx-text-fill: #7f8c8d;");
        lbEtat.setStyle("-fx-font-style: italic; -fx-text-fill: #2c3e50;");

        pbTest.setPrefWidth(400);
        lbResultSans.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        lbResultAvec.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        VBox test100 = new VBox(6, new Label("Mesure sur 100 exécutions par mode :"), pbTest, lbResultSans, lbResultAvec);
        test100.setPadding(new Insets(10));
        test100.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-border-color: #dde3ea; -fx-border-radius: 8;");

        getChildren().addAll(titre, sousTitre, commandes, grille, lbInvariant, lbDetail, lbEtat, test100);
    }

    // ======================= ACTIONS (thread JavaFX) =======================

    private void majMode() {
        if (tgMode.isSelected()) {
            tgMode.setText("AVEC synchronisation");
            tgMode.setStyle("-fx-base: #27ae60; -fx-font-weight: bold;");
        } else {
            tgMode.setText("SANS synchronisation");
            tgMode.setStyle("-fx-base: #c0392b; -fx-font-weight: bold;");
        }
    }

    private void lancerDemo() {
        if (occupe()) {
            return;
        }
        boolean securise = tgMode.isSelected();
        ScenarioDemo s = new ScenarioDemo(securise, UTILISATEURS, COLIS_PAR_UTILISATEUR, LIVREURS, VEHICULES);
        scenario = s;
        verrouillerBoutons(true);
        lbEtat.setText("Démo en cours : " + s.nomMode() + "...");
        demarrerRafraichissement();

        travail = new Thread(() -> {
            try {
                s.demarrer();
                Mesure fin = s.attendreFin(DELAI_MAX_MS);
                Platform.runLater(() -> {
                    arreterRafraichissement();
                    afficher(fin);
                    lbEtat.setText("Démo terminée (" + s.nomMode() + ") : "
                            + (fin.estFausse() ? "exécution FAUSSE." : "exécution correcte."));
                    verrouillerBoutons(false);
                });
            } catch (InterruptedException e) {
                Platform.runLater(() -> verrouillerBoutons(false));
            }
        }, "Demo-Execution");
        travail.setDaemon(true);
        travail.start();
    }

    private void reinitialiser() {
        arreterTout();
        Mesure vide = new Mesure(0, 0, 0, 0, 0, 0, 0, 0, "", false);
        afficher(vide);
        lbInvariant.setText("Invariant : en attente d'une démo");
        lbInvariant.setStyle(styleVoyant("#95a5a6"));
        lbDetail.setText(" ");
        lbEtat.setText("Réinitialisé.");
        pbTest.setProgress(0);
        lbResultSans.setText("SANS synchronisation : - / 100 exécutions fausses");
        lbResultAvec.setText("AVEC synchronisation : - / 100 exécutions fausses");
        lbResultSans.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        lbResultAvec.setStyle("-fx-font-size: 15px; -fx-font-weight: bold;");
        verrouillerBoutons(false);
    }

    private void lancerTest100() {
        if (occupe()) {
            return;
        }
        verrouillerBoutons(true);
        pbTest.setProgress(0);
        lbEtat.setText("Test x100 en cours (environ une minute)...");
        travail = new Thread(() -> {
            try {
                int[] fausses = new int[2];
                int total = 200;
                int fait = 0;
                for (int mode = 0; mode < 2; mode++) {
                    boolean securise = mode == 1;
                    for (int i = 0; i < 100; i++) {
                        ScenarioDemo s = new ScenarioDemo(securise, UTILISATEURS, COLIS_PAR_UTILISATEUR, LIVREURS, VEHICULES);
                        scenario = s;
                        s.demarrer();
                        Mesure m = s.attendreFin(DELAI_MAX_MS);   // join(timeout) : détecte un blocage
                        if (m.estFausse()) {
                            fausses[mode]++;
                        }
                        fait++;
                        double progression = (double) fait / total;
                        int sans = fausses[0], avec = fausses[1];
                        int executionsSans = Math.min(fait, 100), executionsAvec = Math.max(0, fait - 100);
                        Platform.runLater(() -> {
                            pbTest.setProgress(progression);
                            afficher(m);
                            lbResultSans.setText("SANS synchronisation : " + sans + " / " + executionsSans + " exécutions fausses");
                            lbResultAvec.setText("AVEC synchronisation : " + avec + " / " + executionsAvec + " exécutions fausses");
                        });
                    }
                }
                int sans = fausses[0], avec = fausses[1];
                Platform.runLater(() -> {
                    lbResultSans.setText("SANS synchronisation : " + sans + " / 100 exécutions fausses");
                    lbResultAvec.setText("AVEC synchronisation : " + avec + " / 100 exécutions fausses");
                    lbResultSans.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: " + (sans > 0 ? "#c0392b" : "#27ae60") + ";");
                    lbResultAvec.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: " + (avec > 0 ? "#c0392b" : "#27ae60") + ";");
                    lbEtat.setText("Test x100 terminé.");
                    verrouillerBoutons(false);
                });
            } catch (InterruptedException e) {
                Platform.runLater(() -> verrouillerBoutons(false));
            }
        }, "Demo-Test100");
        travail.setDaemon(true);
        travail.start();
    }

    /** À appeler à la fermeture de la fenêtre : arrête proprement tous les threads. */
    public void arreterTout() {
        arreterRafraichissement();
        Thread t = travail;
        if (t != null) {
            t.interrupt();
        }
        ScenarioDemo s = scenario;
        if (s != null) {
            try {
                s.arreter();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        if (t != null) {
            try {
                t.join(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
        travail = null;
    }

    // ======================= RAFRAÎCHISSEMENT =======================

    private void demarrerRafraichissement() {
        arreterRafraichissement();
        tacheRafraichir = rafraichisseur.scheduleAtFixedRate(() -> {
            ScenarioDemo s = scenario;
            if (s != null) {
                Mesure m = s.mesurer();                 // lu dans le thread de fond...
                Platform.runLater(() -> afficher(m));   // ...affiché sur le thread JavaFX
            }
        }, 0, 100, TimeUnit.MILLISECONDS);
    }

    private void arreterRafraichissement() {
        if (tacheRafraichir != null) {
            tacheRafraichir.cancel(false);
            tacheRafraichir = null;
        }
    }

    /** Appelée UNIQUEMENT sur le thread JavaFX. */
    private void afficher(Mesure m) {
        lbEnregistres.setText(String.valueOf(m.enregistres()));
        lbLivres.setText(String.valueOf(m.livres()));
        lbEnAttente.setText(String.valueOf(m.enAttente()));
        bug(lbDoublons, m.doublonsId());
        bug(lbLivres2, m.livres2fois());
        bug(lbPerdus, m.perdus());
        bug(lbErreurs, m.erreurs());
        lbVehicules.setText(String.valueOf(m.vehiculesMax()));
        lbVehicules.setStyle(styleValeur(m.vehiculesMax() > VEHICULES ? "#c0392b" : "#27ae60"));

        String formule = "Enregistrés (" + m.enregistres() + ") = Livrés (" + m.livres()
                + ") + En attente (" + m.enAttente() + ") + Perdus (" + m.perdus() + ")";
        if (!m.termine()) {
            lbInvariant.setText("Invariant (en cours) : " + formule);
            lbInvariant.setStyle(styleVoyant("#7f8c8d"));
        } else if (m.invariantRespecte()) {
            lbInvariant.setText("INVARIANT RESPECTÉ : " + formule + ", aucun colis livré deux fois");
            lbInvariant.setStyle(styleVoyant("#27ae60"));
        } else {
            lbInvariant.setText("INVARIANT VIOLÉ : " + formule + ", " + m.livres2fois() + " colis livrés deux fois");
            lbInvariant.setStyle(styleVoyant("#c0392b"));
        }
        lbDetail.setText(m.derniereErreur().isEmpty() ? " " : "Dernière erreur attrapée : " + m.derniereErreur());
    }

    private static void bug(Label l, int valeur) {
        l.setText(String.valueOf(valeur));
        l.setStyle(styleValeur(valeur > 0 ? "#c0392b" : "#27ae60"));
    }

    private static String styleValeur(String couleur) {
        return "-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: " + couleur + ";";
    }

    private static String styleVoyant(String couleur) {
        return "-fx-background-color: " + couleur + "; -fx-text-fill: white; -fx-font-weight: bold; -fx-background-radius: 6;";
    }

    private boolean occupe() {
        return travail != null && travail.isAlive();
    }

    private void verrouillerBoutons(boolean enCours) {
        btLancer.setDisable(enCours);
        btTest100.setDisable(enCours);
        tgMode.setDisable(enCours);
    }
}
