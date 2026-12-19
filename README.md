# Rapid Colis : simulation d'un système de livraison de colis

**Français** | [English](README_EN.md)

![Java 17+](https://img.shields.io/badge/Java_17+-ED8B00?style=flat&logo=openjdk&logoColor=white)
![JavaFX 21](https://img.shields.io/badge/JavaFX_21-1B4F8A?style=flat&logo=openjdk&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?style=flat&logo=apachemaven&logoColor=white)

**Que se passe-t-il quand plusieurs threads se partagent le même entrepôt ?** Sans synchronisation, 100 exécutions sur 100 sont fausses. Avec, aucune.

![Simulation : les colis passent de « En attente » à « Livré » en temps réel](docs/demo.gif)

Projet du module **Programmation parallèle et concurrente** (groupe B).
Application Java qui simule un service de livraison express de colis, inspiré de **Rapid-Poste** de la Poste Tunisienne :
plusieurs utilisateurs enregistrent des colis **en même temps**, des livreurs les chargent et les livrent,
et une interface **JavaFX** affiche l'état de chaque colis en temps réel.

Les trois outils de synchronisation demandés sont utilisés : **threads**, **sémaphores** et **moniteurs**.

## Innovation

- **Les bugs de concurrence deviennent visibles** : le même scénario tourne avec et sans synchronisation, et on voit les colis perdus ou livrés deux fois.
- **Une preuve, pas une promesse** : un vérificateur indépendant contrôle chaque exécution, et le test x100 compte les erreurs.
- **Les threads en direct** : l'interface montre l'état réel de chaque thread Java, les quais et l'entrepôt.

---

## 1. Fonctionnalités

| Exigence de l'énoncé | Où c'est réalisé |
|---|---|
| Enregistrement concurrent des colis par plusieurs utilisateurs (threads) | `Utilisateur` (un thread par utilisateur) + bouton **Guichet** (un thread par enregistrement manuel) |
| Synchronisation pour éviter les conflits | `Entrepot` (moniteur), `Statistiques` (sémaphore binaire), `AtomicInteger` pour les numéros, liste synchronisée |
| Traçabilité : état et localisation en temps réel | Colonne « Localisation actuelle » + champ **Suivre un colis** (recherche par n° de suivi `RP000000012TN`, ville ou expéditeur) |
| Livraison et marquage « Livré » à destination | `Livreur` : charge au quai, part en tournée, marque chaque colis `LIVRE` à son arrivée |
| Interface graphique (JavaFX) montrant les états | `InterfaceLivraison` : tableau coloré (Enregistré, En attente, En chargement, En transit, Livré), filtres, statistiques, état des threads, journal |

![Capture de l'interface](docs/capture.png)

Contrôles disponibles : paramètres (nombre d'utilisateurs, de livreurs, de quais, capacité de l'entrepôt et des camions),
**Démarrer**, **Pause / Reprendre**, **Arrêter**, curseur de **vitesse**.


```
 Enregistré ──► En attente ──► En chargement ──► En transit ──► Livré
 (utilisateur)  (entrepôt)     (quai n)          (camion)       (destination)
```

---

## 2. Lancer le projet

Il faut **Java 17 ou plus récent** (JDK). Vérifier avec `java -version`.

### Option A : le fichier prêt à lancer (le plus simple)
Le fichier `RapidColis.jar` contient déjà JavaFX (Windows, Linux et macOS) :
```bash
java -jar RapidColis.jar
```
Sous Windows on peut aussi double-cliquer sur `lancer.bat`.

### Option B : avec Maven
```bash
mvn javafx:run
```

### Option C : dans un IDE (IntelliJ IDEA, NetBeans, Eclipse)
Ouvrir le dossier comme **projet Maven** (le fichier `pom.xml` télécharge JavaFX tout seul),
puis exécuter la classe `livraison.Main`.

---

## 3. Architecture

```
src/main/java/livraison/
├── Main.java                 Point d'entrée (lance l'interface)
├── InterfaceLivraison.java   Interface JavaFX
├── Simulation.java           Crée les objets partagés et les threads
│
├── Acteur.java               Classe de base des threads (hérite de Thread)
├── Utilisateur.java          THREAD producteur : enregistre et dépose des colis
├── Livreur.java              THREAD consommateur : charge et livre des colis
│
├── Entrepot.java             MONITEUR : tampon borné (synchronized / wait / notifyAll)
├── ControleSimulation.java   MONITEUR : pause / reprise de tous les threads
├── QuaisChargement.java      SÉMAPHORE à compteur : N quais de chargement
├── Statistiques.java         SÉMAPHORE binaire (mutex) : compteurs partagés
│
├── Colis.java                Donnée partagée (champs volatile)
├── EtatColis.java            États possibles d'un colis
└── Journal.java              Journal des événements (méthodes synchronized)
```

### Diagramme de fonctionnement

```mermaid
flowchart LR
    U1[Utilisateur-1<br/>thread] -->|deposer| E
    U2[Utilisateur-2<br/>thread] -->|deposer| E
    G[Guichet<br/>thread] -->|deposer| E
    E[(Entrepôt<br/>MONITEUR<br/>capacité N)] -->|retirer| L1[Livreur-1<br/>thread]
    E -->|retirer| L2[Livreur-2<br/>thread]
    L1 -->|acquire / release| Q{{Quais<br/>SÉMAPHORE}}
    L2 -->|acquire / release| Q
    Q --> D[Livraison<br/>état = Livré]
```

C'est le schéma classique **producteurs / consommateurs** :
les utilisateurs produisent des colis, les livreurs les consomment, l'entrepôt est le tampon partagé.

---

## 4. Choix de synchronisation

### 4.1 Threads
- Chaque **utilisateur** et chaque **livreur** est un thread (`Acteur extends Thread`), ils s'exécutent en parallèle.
- Le bouton **Enregistrer le colis** du guichet crée un nouveau thread à chaque clic : l'interface ne se bloque jamais,
  même si l'entrepôt est plein.
- La table « Threads en cours » affiche l'état Java réel de chaque thread (`getState()`) :
  *Actif*, *En attente* (dans `wait()` ou `acquire()`), *Endormi* (dans `sleep()`), *Terminé*.
- L'arrêt se fait proprement avec `interrupt()` : chaque thread attrape `InterruptedException` et se termine.

### 4.2 Moniteur : l'entrepôt (`Entrepot`)
Problème : plusieurs utilisateurs déposent et plusieurs livreurs retirent dans **la même file**. Sans protection,
deux threads pourraient modifier la `LinkedList` en même temps et la corrompre (colis perdus ou livrés deux fois).

Solution : un **moniteur Java**.
- `deposer()` et `retirer()` sont `synchronized` : **exclusion mutuelle**, un seul thread à la fois dans l'entrepôt.
- Entrepôt **plein** : l'utilisateur appelle `wait()` (il s'endort et libère le verrou).
- Entrepôt **vide** : le livreur appelle `wait()`.
- Après chaque dépôt ou retrait : `notifyAll()` réveille les threads en attente, qui re-testent leur condition.

```java
public synchronized void deposer(Colis colis, String qui) throws InterruptedException {
    while (file.size() >= capacite) {   // condition re-testée après chaque réveil
        wait();
    }
    file.addLast(colis);
    notifyAll();                        // réveille les livreurs
}
```

Pourquoi `while` et pas `if` ? Un thread réveillé n'a pas de garantie que la condition est vraie
(un autre thread a pu passer avant lui, ou réveil intempestif). On re-teste donc toujours la condition.

Pourquoi `notifyAll()` et pas `notify()` ? Producteurs et consommateurs attendent sur **le même** moniteur.
`notify()` pourrait réveiller un thread du mauvais type (un utilisateur au lieu d'un livreur) et bloquer le système.

### 4.3 Moniteur : pause / reprise (`ControleSimulation`)
Le bouton **Pause** met `enPause = true`. Chaque thread appelle régulièrement `attendreSiPause()`,
qui fait `wait()` tant que la pause est active. **Reprendre** remet `enPause = false` et fait `notifyAll()`.

### 4.4 Sémaphore à compteur : les quais de chargement (`QuaisChargement`)
L'entrepôt n'a que **N quais**. Au plus N livreurs peuvent charger en même temps : c'est exactement le rôle
d'un sémaphore initialisé à N.
- `acquire()` (opération **P**) : prend un quai, ou attend si les N sont occupés.
- `release()` (opération **V**) : libère le quai, dans un bloc `finally` pour qu'il soit toujours rendu.
- `new Semaphore(n, true)` : sémaphore **équitable** (ordre d'arrivée, pas de famine).

L'interface montre les permis disponibles du sémaphore et quel livreur occupe chaque quai.

### 4.5 Sémaphore binaire : les statistiques (`Statistiques`)
Les compteurs (colis enregistrés, livrés, tournées, poids) sont modifiés par tous les threads.
`compteur++` n'est pas atomique (lire, ajouter, écrire) : deux threads peuvent perdre une mise à jour.
Un `Semaphore(1)` sert de **mutex** autour de chaque modification.

### 4.6 Autres protections
| Donnée partagée | Protection | Raison |
|---|---|---|
| Numéro de colis | `AtomicInteger.incrementAndGet()` | deux utilisateurs ne peuvent pas obtenir le même numéro |
| Registre de tous les colis | `Collections.synchronizedList` + copie sous `synchronized` | ajouts concurrents, lecture par l'interface |
| État / localisation d'un colis | champs `volatile` | l'interface voit toujours la dernière valeur écrite par un livreur |
| Journal | méthodes `synchronized` | les lignes de plusieurs threads ne se mélangent pas |
| Interface JavaFX | seulement modifiée par le thread JavaFX (`Timeline` toutes les 200 ms) | JavaFX n'est pas thread-safe |

### 4.7 Absence d'interblocage
- Un thread ne tient jamais deux verrous en même temps : le livreur sort du moniteur `Entrepot`
  **avant** de demander un quai au sémaphore.
- Le quai est toujours libéré dans un `finally`.
- Le sémaphore des quais est équitable, donc pas de famine.

---

## 5. Mode démonstration : SANS / AVEC synchronisation

Le bouton violet **Mode démonstration** ouvre une fenêtre qui **prouve par la mesure** pourquoi la synchronisation est nécessaire.
Le même scénario (4 utilisateurs × 50 colis, 3 livreurs, 2 véhicules) est exécuté sur deux implémentations du même tampon ;
seul le tampon change, le reste du code est identique.

![Mode démonstration](docs/demo.png)

### Design

```
src/main/java/livraison/demo/
├── service/GestionnaireColis.java    Interface : nouvelId(), enregistrer(), prendre(), nbEnAttente()...
├── service/GestionnaireNonSafe.java  Volontairement SANS verrou (ArrayList, int++, tester-puis-agir)
├── service/GestionnaireSafe.java     Moniteur (verrou privé + wait/notifyAll), AtomicInteger, Semaphore(N)
├── service/Verificateur.java         Détecteur de bugs indépendant (AtomicInteger, ConcurrentHashMap)
├── service/Mesure.java               Résultat immuable d'une mesure (record)
├── service/ScenarioDemo.java         Lance les threads, arrêt propre (volatile + interrupt + join)
├── service/TestDemoConsole.java      Scénario de test en console
└── ui/PanneauDemo.java               Fenêtre JavaFX (bascule, compteurs, voyant, Test x100)
```

- **GestionnaireNonSafe** ouvre exprès une fenêtre de concurrence (`Thread.sleep(1)`) entre la vérification et l'écriture,
  pour que les bugs apparaissent à chaque exécution.
- **Verificateur** ne dépend pas de la structure testée : il utilise uniquement `AtomicInteger` et `ConcurrentHashMap`,
  et suit les colis **par objet** (pas par ID, puisque l'ID peut être faux). Il compte les doublons d'ID, les colis livrés
  deux fois, les colis perdus et les exceptions attrapées (sans planter l'application).
- Invariant affiché : **Enregistrés = Livrés + En attente + Perdus**, avec un voyant vert (respecté) ou rouge (violé).
  Un colis non livré n'est déclaré « perdu » qu'à la fin de la démo, quand tous les livreurs ont vidé le tampon.
- Toutes les mises à jour de l'interface passent par `Platform.runLater(...)` ; la démo et le test x100 tournent
  dans des threads de fond, l'interface ne se fige jamais.

### Problème → cause → solution

| Problème observé (mode SANS) | Cause | Solution (mode AVEC) |
|---|---|---|
| Doublons d'ID | `prochainId++` = lire / ajouter / écrire, deux threads lisent la même valeur | `AtomicInteger.incrementAndGet()` : opération indivisible |
| Colis livrés deux fois | « tester EN_ATTENTE » puis « passer EN_TRANSIT » n'est pas atomique | test et retrait dans le même bloc `synchronized (verrou)` |
| Colis perdus / exceptions | `ArrayList` modifiée par plusieurs threads sans verrou | `LinkedList` protégée par un moniteur (verrou privé `final Object`) |
| Livreur qui boucle sur une file vide | attente active | `while (file.isEmpty()) verrou.wait();` + `notifyAll()` |
| Trop de véhicules en même temps | aucune limite | `Semaphore(2, true)` : `acquire()` puis `release()` dans un `finally` |
| Threads qui ne s'arrêtent pas | drapeau lu depuis un cache | `volatile boolean actif` + `interrupt()` + `join(timeout)` |

Choix de détail :
- **verrou privé** (`private final Object verrou`) plutôt que `this`, une `String` littérale ou un `Integer` : personne d'autre ne peut le prendre ;
- **`while` et pas `if`** autour de `wait()` : la condition est re-testée après chaque réveil ;
- **`notifyAll()` et pas `notify()`** : producteurs et livreurs attendent sur le même verrou ;
- **blocs `synchronized` courts** : la livraison (longue) se fait hors verrou ;
- aucun `Thread.stop()`, `suspend()` ou `resume()` (obsolètes et dangereux).

### Résultats mesurés (Test x100)

| Mode | Exécutions fausses |
|---|---|
| SANS synchronisation | **100 / 100** (ex. 149 doublons d'ID, 194 colis livrés 2 fois, 2 perdus sur 200) |
| AVEC synchronisation | **0 / 100** |

Une exécution est **fausse** s'il y a au moins un doublon, une perte ou une erreur (un blocage détecté par `join(timeout)` compte comme erreur).

### Scénario de test

1. Lancer l'application, cliquer sur **Mode démonstration**.
2. Mode **SANS synchronisation** → **Lancer la démo** : les compteurs Doublons d'ID, Livrés 2 fois (et souvent Perdus) passent au rouge, voyant **INVARIANT VIOLÉ**.
3. Basculer sur **AVEC synchronisation** → **Lancer la démo** : tous les compteurs de bugs restent à 0 (vert), 200 livrés, voyant **INVARIANT RESPECTÉ**.
4. **Test x100** (environ une minute) : `SANS : 100 / 100 exécutions fausses`, `AVEC : 0 / 100`.

Version console, sans interface :
```bash
java -cp RapidColis.jar livraison.demo.service.TestDemoConsole 20
```

---

## 6. Test de cohérence

Avec 10 utilisateurs × 30 colis, 5 colis au guichet, 6 livreurs, 2 quais et un entrepôt de capacité 5,
à vitesse ×40 : **305 colis enregistrés, 305 numéros uniques, 305 livrés**, entrepôt vide, 2 quais libres à la fin,
et tous les threads terminés après l'arrêt. Aucun colis perdu ni livré deux fois.

---

## 7. Technologies
- Java 17+
- JavaFX 21 (interface graphique)
- `java.util.concurrent.Semaphore`, `java.util.concurrent.atomic.AtomicInteger`
- Maven

Rapport complet : [docs/Rapport_RapidColis.pdf](docs/Rapport_RapidColis.pdf)

## Auteur

Seif El Islam Elanes
