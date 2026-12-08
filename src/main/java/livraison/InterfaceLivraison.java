package livraison;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.beans.property.SimpleObjectProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Interface graphique JavaFX.
 *
 * RÈGLE IMPORTANTE : les composants JavaFX ne doivent être modifiés QUE par le
 * thread JavaFX ("JavaFX Application Thread"). Les threads de la simulation ne
 * touchent donc jamais l'interface : une Timeline (exécutée sur le thread JavaFX)
 * vient lire l'état de la simulation toutes les 200 ms et met l'écran à jour.
 */
public class InterfaceLivraison extends Application {

    private Simulation simulation;
    private boolean finAnnoncee;

    // --- Paramètres ---
    private final Spinner<Integer> spUtilisateurs = spinner(1, 10, 3);
    private final Spinner<Integer> spColis = spinner(1, 50, 8);
    private final Spinner<Integer> spLivreurs = spinner(1, 10, 3);
    private final Spinner<Integer> spCamion = spinner(1, 10, 3);
    private final Spinner<Integer> spEntrepot = spinner(1, 30, 5);
    private final Spinner<Integer> spQuais = spinner(1, 6, 2);
    private final Slider slVitesse = new Slider(0.25, 4, 1);

    private final Button btDemarrer = new Button("Démarrer");
    private final Button btPause = new Button("Pause");
    private final Button btArreter = new Button("Arrêter");
    private final Button btDemo = new Button("Mode démonstration");
    private final Label lbStatut = new Label("Prêt. Choisissez les paramètres puis cliquez sur Démarrer.");

    // --- Entrepôt / quais / statistiques ---
    private final ProgressBar pbEntrepot = new ProgressBar(0);
    private final Label lbEntrepot = new Label("0 / 0");
    private final FlowPane casesEntrepot = new FlowPane(4, 4);
    private final HBox boiteQuais = new HBox(8);
    private final Label lbQuais = new Label();
    private final Label[] cartes = new Label[6];

    // --- Tableaux ---
    private final ObservableList<Colis> donneesColis = FXCollections.observableArrayList();
    private final FilteredList<Colis> colisFiltres = new FilteredList<>(donneesColis, c -> true);
    private final Set<Integer> idsAffiches = new HashSet<>();
    private final TableView<Colis> tableColis = new TableView<>(colisFiltres);
    private final ObservableList<Acteur> donneesThreads = FXCollections.observableArrayList();
    private final TableView<Acteur> tableThreads = new TableView<>(donneesThreads);
    private final ComboBox<String> cbFiltre = new ComboBox<>();
    private final TextField tfRecherche = new TextField();

    // --- Guichet ---
    private final TextField tfExpediteur = new TextField();
    private final ComboBox<String> cbDestination = new ComboBox<>();
    private final Spinner<Double> spPoids = new Spinner<>(0.1, 50.0, 2.0, 0.5);
    private final Button btEnregistrer = new Button("Enregistrer le colis");

    private final TextArea journal = new TextArea();

    public static void main(String[] args) {
        launch(args);
    }

    @Override
    public void start(Stage stage) {
        BorderPane racine = new BorderPane();
        racine.setTop(construireEnTete());
        racine.setLeft(construireColonneGauche());
        racine.setCenter(construireCentre());
        racine.setBottom(construireJournal());
        racine.setStyle("-fx-font-family: 'Segoe UI', 'Arial'; -fx-font-size: 13px; -fx-background-color: #f4f6f9;");

        // Rafraîchissement périodique de l'écran, sur le thread JavaFX
        Timeline rafraichir = new Timeline(new KeyFrame(Duration.millis(200), e -> rafraichir()));
        rafraichir.setCycleCount(Timeline.INDEFINITE);
        rafraichir.play();

        Scene scene = new Scene(racine, 1350, 860);
        stage.setTitle("Rapid Colis - Simulation de livraison de colis (programmation parallèle et concurrente)");
        stage.setScene(scene);
        stage.setMinWidth(1100);
        stage.setMinHeight(700);
        stage.setOnCloseRequest(e -> {
            if (simulation != null) {
                simulation.arreter();
            }
        });
        stage.show();
        majBoutons();
    }

    // ===================================================================
    //                      CONSTRUCTION DE L'INTERFACE
    // ===================================================================

    private Pane construireEnTete() {
        Label titre = new Label("Rapid Colis : simulation d'un système de livraison");
        titre.setStyle("-fx-font-size: 22px; -fx-font-weight: bold; -fx-text-fill: white;");
        Label sousTitre = new Label("Inspiré du service Rapid-Poste • Threads • Sémaphores • Moniteurs (synchronized / wait / notifyAll)");
        sousTitre.setStyle("-fx-text-fill: #dfe6ee;");
        VBox bandeau = new VBox(2, titre, sousTitre);
        bandeau.setPadding(new Insets(12, 16, 12, 16));
        bandeau.setStyle("-fx-background-color: linear-gradient(to right, #1e3c72, #2a5298);");

        GridPane params = new GridPane();
        params.setHgap(10);
        params.setVgap(6);
        params.addRow(0, new Label("Utilisateurs :"), spUtilisateurs, new Label("Colis / utilisateur :"), spColis,
                new Label("Livreurs :"), spLivreurs, new Label("Capacité camion :"), spCamion);
        params.addRow(1, new Label("Capacité entrepôt :"), spEntrepot, new Label("Quais de chargement :"), spQuais,
                new Label("Vitesse :"), slVitesse);
        GridPane.setColumnSpan(slVitesse, 3);
        slVitesse.setShowTickLabels(true);
        slVitesse.setMajorTickUnit(1);
        slVitesse.valueProperty().addListener((o, a, v) -> {
            if (simulation != null) {
                simulation.getControle().setVitesse(v.doubleValue());
            }
        });

        btDemarrer.setStyle("-fx-base: #27ae60; -fx-font-weight: bold;");
        btPause.setStyle("-fx-base: #f39c12; -fx-font-weight: bold;");
        btArreter.setStyle("-fx-base: #c0392b; -fx-font-weight: bold;");
        for (Button b : new Button[] { btDemarrer, btPause, btArreter }) {
            b.setPrefWidth(110);
        }
        btDemarrer.setOnAction(e -> demarrer());
        btPause.setOnAction(e -> basculerPause());
        btArreter.setOnAction(e -> arreter());

        btDemo.setStyle("-fx-base: #8e44ad; -fx-font-weight: bold;");
        btDemo.setOnAction(e -> ouvrirModeDemo());
        HBox ligneBoutons = new HBox(8, btDemarrer, btPause, btArreter);
        btDemo.setMaxWidth(Double.MAX_VALUE);
        VBox boutons = new VBox(8, ligneBoutons, btDemo);
        HBox ligne = new HBox(24, params, boutons);
        ligne.setAlignment(Pos.CENTER_LEFT);
        lbStatut.setStyle("-fx-text-fill: #2c3e50; -fx-font-style: italic;");
        VBox zone = new VBox(8, ligne, lbStatut);
        zone.setPadding(new Insets(10, 16, 10, 16));
        zone.setStyle("-fx-background-color: white; -fx-border-color: #dde3ea; -fx-border-width: 0 0 1 0;");
        return new VBox(bandeau, zone);
    }

    @SuppressWarnings("deprecation")
    private Pane construireColonneGauche() {
        // Statistiques
        String[] titres = { "Enregistrés", "En attente", "En transit", "Livrés", "Tournées", "Poids livré" };
        String[] couleurs = { "#7f8c8d", "#e1b12c", "#4a90e2", "#27ae60", "#8e44ad", "#16a085" };
        GridPane grille = new GridPane();
        grille.setHgap(8);
        grille.setVgap(8);
        for (int i = 0; i < cartes.length; i++) {
            cartes[i] = new Label("0");
            cartes[i].setStyle("-fx-font-size: 17px; -fx-font-weight: bold; -fx-text-fill: white;");
            Label t = new Label(titres[i]);
            t.setStyle("-fx-text-fill: white;");
            VBox carte = new VBox(0, cartes[i], t);
            carte.setPadding(new Insets(3, 10, 3, 10));
            carte.setPrefWidth(118);
            carte.setStyle("-fx-background-color: " + couleurs[i] + "; -fx-background-radius: 8;");
            grille.add(carte, i % 3, i / 3);
        }

        // Entrepôt (moniteur)
        pbEntrepot.setPrefWidth(290);
        casesEntrepot.setPrefWrapLength(370);
        VBox entrepot = section("Entrepôt / centre de tri (moniteur)",
                new HBox(10, pbEntrepot, lbEntrepot), casesEntrepot);

        // Quais (sémaphore)
        VBox quais = section("Quais de chargement (sémaphore à compteur)", lbQuais, boiteQuais);

        // Threads
        tableThreads.getColumns().add(colonne("Thread", 105, a -> a.getName()));
        tableThreads.getColumns().add(colonne("État Java", 110, a -> a.getEtatThread()));
        tableThreads.getColumns().add(colonne("Activité", 185, a -> a.getActivite()));
        tableThreads.setPlaceholder(new Label("Aucun thread lancé"));
        tableThreads.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(tableThreads, Priority.ALWAYS);
        VBox threads = section("Threads en cours (état réel de chaque thread Java)", tableThreads);
        VBox.setVgrow(threads, Priority.ALWAYS);

        VBox colonne = new VBox(10, section("Statistiques (sémaphore binaire)", grille), entrepot, quais, threads);
        colonne.setPadding(new Insets(10));
        colonne.setPrefWidth(420);
        return colonne;
    }

    @SuppressWarnings("deprecation")
    private Pane construireCentre() {
        // Guichet : enregistrement manuel d'un colis
        tfExpediteur.setPromptText("Nom de l'expéditeur");
        tfExpediteur.setPrefWidth(160);
        cbDestination.getItems().addAll(Utilisateur.VILLES);
        cbDestination.getSelectionModel().selectFirst();
        spPoids.setEditable(true);
        spPoids.setPrefWidth(90);
        btEnregistrer.setStyle("-fx-base: #2a5298; -fx-font-weight: bold;");
        btEnregistrer.setOnAction(e -> enregistrerManuellement());
        HBox guichet = new HBox(8, new Label("Expéditeur :"), tfExpediteur, new Label("Destination :"), cbDestination,
                new Label("Poids (kg) :"), spPoids, btEnregistrer);
        guichet.setAlignment(Pos.CENTER_LEFT);

        // Filtres / suivi
        cbFiltre.getItems().add("Tous");
        for (EtatColis e : EtatColis.values()) {
            cbFiltre.getItems().add(e.toString());
        }
        cbFiltre.getSelectionModel().selectFirst();
        cbFiltre.setOnAction(e -> appliquerFiltre());
        tfRecherche.setPromptText("N° de suivi (RP...TN), ville ou expéditeur");
        tfRecherche.setPrefWidth(240);
        tfRecherche.textProperty().addListener((o, a, b) -> appliquerFiltre());
        HBox filtres = new HBox(8, new Label("Afficher :"), cbFiltre, new Label("Suivre un colis :"), tfRecherche);
        filtres.setAlignment(Pos.CENTER_LEFT);

        // Table des colis
        tableColis.getColumns().add(colonne("N° de suivi", 125, Colis::getNumeroSuivi));
        tableColis.getColumns().add(colonne("Expéditeur", 120, Colis::getExpediteur));
        tableColis.getColumns().add(colonne("Destination", 100, Colis::getDestination));
        tableColis.getColumns().add(colonne("Poids", 65, c -> c.getPoids() + " kg"));
        TableColumn<Colis, EtatColis> colEtat = new TableColumn<>("État");
        colEtat.setPrefWidth(120);
        colEtat.setCellValueFactory(d -> new SimpleObjectProperty<>(d.getValue().getEtat()));
        colEtat.setCellFactory(col -> new TableCell<Colis, EtatColis>() {
            @Override
            protected void updateItem(EtatColis etat, boolean vide) {
                super.updateItem(etat, vide);
                if (vide || etat == null) {
                    setText(null);
                    setStyle("");
                } else {
                    setText(etat.toString());
                    setStyle("-fx-background-color: " + etat.getCouleur() + "; -fx-font-weight: bold; -fx-alignment: CENTER;");
                }
            }
        });
        tableColis.getColumns().add(colEtat);
        tableColis.getColumns().add(colonne("Localisation actuelle", 200, Colis::getLocalisation));
        tableColis.getColumns().add(colonne("Livreur", 90, Colis::getLivreur));
        tableColis.setPlaceholder(new Label("Aucun colis pour l'instant"));
        tableColis.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        VBox.setVgrow(tableColis, Priority.ALWAYS);

        VBox centre = new VBox(10,
                section("Guichet : enregistrer un colis à la main (lance un thread)", guichet),
                section("Suivi des colis en temps réel", filtres, tableColis));
        VBox.setVgrow(centre.getChildren().get(1), Priority.ALWAYS);
        centre.setPadding(new Insets(10, 10, 10, 0));
        return centre;
    }

    private Pane construireJournal() {
        journal.setEditable(false);
        journal.setPrefRowCount(5);
        journal.setStyle("-fx-font-family: 'Consolas', 'Monospaced'; -fx-font-size: 12px;");
        VBox v = section("Journal des événements", journal);
        v.setPadding(new Insets(0, 10, 10, 10));
        return v;
    }

    // ===================================================================
    //                              ACTIONS
    // ===================================================================

    private void demarrer() {
        if (simulation != null) {
            simulation.arreter();
        }
        donneesColis.clear();
        idsAffiches.clear();
        journal.clear();
        finAnnoncee = false;
        simulation = new Simulation(spUtilisateurs.getValue(), spColis.getValue(), spLivreurs.getValue(),
                spCamion.getValue(), spEntrepot.getValue(), spQuais.getValue());
        simulation.getControle().setVitesse(slVitesse.getValue());
        donneesThreads.setAll(simulation.getActeurs());
        simulation.demarrer();
        lbStatut.setText("Simulation en cours...");
        majBoutons();
    }

    private void basculerPause() {
        if (simulation == null) {
            return;
        }
        ControleSimulation c = simulation.getControle();
        if (c.estEnPause()) {
            c.reprendre();
            simulation.getJournal().log("=== Reprise ===");
            lbStatut.setText("Simulation en cours...");
        } else {
            c.pause();
            simulation.getJournal().log("=== Pause ===");
            lbStatut.setText("En pause : les threads sont bloqués dans wait() du moniteur ControleSimulation.");
        }
        majBoutons();
    }

    private void arreter() {
        if (simulation != null) {
            simulation.arreter();
            lbStatut.setText("Simulation arrêtée. Cliquez sur Démarrer pour recommencer.");
        }
        majBoutons();
    }

    private void enregistrerManuellement() {
        if (simulation == null) {
            demarrer();
        }
        String nom = tfExpediteur.getText().trim();
        if (nom.isEmpty()) {
            nom = "Client au guichet";
        }
        simulation.enregistrerDepuisGuichet(nom, cbDestination.getValue(), spPoids.getValue());
        tfExpediteur.clear();
    }

    /** Ouvre le "Mode démonstration" dans une fenêtre séparée (SANS / AVEC synchronisation). */
    private void ouvrirModeDemo() {
        livraison.demo.ui.PanneauDemo panneau = new livraison.demo.ui.PanneauDemo();
        Stage fenetre = new Stage();
        fenetre.setTitle("Mode démonstration - SANS / AVEC synchronisation");
        fenetre.setScene(new Scene(panneau, 820, 600));
        fenetre.setOnCloseRequest(e -> panneau.arreterTout());
        fenetre.show();
    }

    private void majBoutons() {
        boolean active = simulation != null && !estArretee();
        btPause.setDisable(!active);
        btArreter.setDisable(!active);
        btPause.setText(active && simulation.getControle().estEnPause() ? "Reprendre" : "Pause");
    }

    private boolean estArretee() {
        for (Acteur a : simulation.getActeurs()) {
            if (a.isAlive()) {
                return false;
            }
        }
        return true;
    }

    private void appliquerFiltre() {
        String etat = cbFiltre.getValue();
        String texte = tfRecherche.getText() == null ? "" : tfRecherche.getText().trim().toLowerCase();
        colisFiltres.setPredicate(c -> {
            if (etat != null && !"Tous".equals(etat) && !c.getEtat().toString().equals(etat)) {
                return false;
            }
            if (texte.isEmpty()) {
                return true;
            }
            return c.getNumeroSuivi().toLowerCase().contains(texte)
                    || String.valueOf(c.getId()).equals(texte)
                    || c.getDestination().toLowerCase().contains(texte)
                    || c.getExpediteur().toLowerCase().contains(texte);
        });
    }

    // ===================================================================
    //                 RAFRAÎCHISSEMENT (thread JavaFX uniquement)
    // ===================================================================

    private void rafraichir() {
        if (simulation == null) {
            return;
        }
        // Nouvelles lignes du journal
        List<String> lignes = simulation.getJournal().extraireNouvelles();
        for (String l : lignes) {
            journal.appendText(l + "\n");
        }

        // Nouveaux colis
        int enAttente = 0, enTransit = 0;
        for (Colis c : simulation.getColis()) {
            if (idsAffiches.add(c.getId())) {
                donneesColis.add(c);
            }
            if (c.getEtat() == EtatColis.EN_ATTENTE) enAttente++;
            if (c.getEtat() == EtatColis.EN_TRANSIT || c.getEtat() == EtatColis.EN_CHARGEMENT) enTransit++;
        }
        appliquerFiltre();
        tableColis.refresh();

        // Threads (le guichet peut en avoir ajouté)
        if (donneesThreads.size() != simulation.getActeurs().size()) {
            donneesThreads.setAll(simulation.getActeurs());
        }
        tableThreads.refresh();

        // Statistiques
        double[] s = simulation.getStatistiques().instantane();
        cartes[0].setText(String.valueOf((int) s[0]));
        cartes[1].setText(String.valueOf(enAttente));
        cartes[2].setText(String.valueOf(enTransit));
        cartes[3].setText(String.valueOf((int) s[1]));
        cartes[4].setText(String.valueOf((int) s[2]));
        cartes[5].setText(String.format("%.1f kg", s[3]));

        // Entrepôt
        Entrepot ent = simulation.getEntrepot();
        int n = ent.getNombreColis();
        pbEntrepot.setProgress((double) n / ent.getCapacite());
        pbEntrepot.setStyle(n >= ent.getCapacite() ? "-fx-accent: #c0392b;" : "-fx-accent: #f39c12;");
        lbEntrepot.setText(n + " / " + ent.getCapacite() + (n >= ent.getCapacite() ? "  PLEIN" : ""));
        casesEntrepot.getChildren().clear();
        for (int i = 0; i < ent.getCapacite(); i++) {
            Rectangle r = new Rectangle(22, 22);
            r.setArcWidth(5);
            r.setArcHeight(5);
            r.setFill(i < n ? Color.web(EtatColis.EN_ATTENTE.getCouleur()) : Color.web("#ecf0f1"));
            r.setStroke(Color.web("#95a5a6"));
            casesEntrepot.getChildren().add(r);
        }

        // Quais
        QuaisChargement q = simulation.getQuais();
        String[] occupants = q.getOccupants();
        lbQuais.setText("Permis disponibles du sémaphore : " + q.getQuaisLibres() + " / " + q.getNombreQuais());
        boiteQuais.getChildren().clear();
        for (int i = 0; i < occupants.length; i++) {
            boolean libre = occupants[i] == null;
            Label l = new Label("Quai " + (i + 1) + "\n" + (libre ? "libre" : occupants[i]));
            l.setAlignment(Pos.CENTER);
            l.setMinSize(84, 50);
            l.setStyle("-fx-alignment: center; -fx-text-alignment: center; -fx-background-radius: 6; -fx-font-weight: bold; "
                    + "-fx-background-color: " + (libre ? "#d5f5e3" : "#f5b7b1") + ";");
            boiteQuais.getChildren().add(l);
        }

        // Fin de la simulation
        if (!finAnnoncee && simulation.toutEstLivre()) {
            finAnnoncee = true;
            simulation.getJournal().log("=== Tous les colis ont été livrés ===");
            lbStatut.setText("Tous les colis ont été livrés. Les livreurs attendent de nouveaux colis (guichet) ou cliquez sur Arrêter.");
        }
        majBoutons();
    }

    // ===================================================================
    //                              OUTILS
    // ===================================================================

    private static Spinner<Integer> spinner(int min, int max, int defaut) {
        Spinner<Integer> s = new Spinner<>(min, max, defaut);
        s.setPrefWidth(75);
        s.setEditable(true);
        return s;
    }

    private static VBox section(String titre, javafx.scene.Node... contenu) {
        Label t = new Label(titre);
        t.setStyle("-fx-font-weight: bold; -fx-text-fill: #1e3c72;");
        VBox v = new VBox(6, t);
        v.getChildren().addAll(contenu);
        v.setPadding(new Insets(10));
        v.setStyle("-fx-background-color: white; -fx-background-radius: 8; -fx-border-color: #dde3ea; -fx-border-radius: 8;");
        return v;
    }

    private static <T> TableColumn<T, String> colonne(String titre, double largeur,
                                                      java.util.function.Function<T, String> valeur) {
        TableColumn<T, String> c = new TableColumn<>(titre);
        c.setPrefWidth(largeur);
        c.setCellValueFactory(d -> new SimpleStringProperty(valeur.apply(d.getValue())));
        return c;
    }
}
