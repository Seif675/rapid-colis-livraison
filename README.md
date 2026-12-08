# Rapid Colis : simulation d'un système de livraison de colis

Projet du module **Programmation parallèle et concurrente** (groupe B).
Application Java qui simule un service de livraison express de colis, inspiré de **Rapid-Poste** de la Poste Tunisienne :
plusieurs utilisateurs enregistrent des colis **en même temps**, des livreurs les chargent et les livrent,
et une interface **JavaFX** affiche l'état de chaque colis en temps réel.

Les trois outils de synchronisation demandés sont utilisés : **threads**, **sémaphores** et **moniteurs**.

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

## 5. Test de cohérence

Avec 10 utilisateurs × 30 colis, 5 colis au guichet, 6 livreurs, 2 quais et un entrepôt de capacité 5,
à vitesse ×40 : **305 colis enregistrés, 305 numéros uniques, 305 livrés**, entrepôt vide, 2 quais libres à la fin,
et tous les threads terminés après l'arrêt. Aucun colis perdu ni livré deux fois.

---

## 6. Technologies
- Java 17+
- JavaFX 21 (interface graphique)
- `java.util.concurrent.Semaphore`, `java.util.concurrent.atomic.AtomicInteger`
- Maven
