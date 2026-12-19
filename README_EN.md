# Rapid Colis: concurrent parcel delivery simulation

[Français](README.md) | **English**

Java application that simulates an express parcel delivery service, inspired by the Tunisian Post's **Rapid-Poste**. Several users register parcels **at the same time**, drivers load and deliver them, and a **JavaFX** interface shows the state of every parcel in real time.

![Simulation: parcels go from waiting to delivered in real time](docs/demo.gif)

Project for the *Parallel and Concurrent Programming* course (group B), built with **threads**, **semaphores** and **monitors**.

## Features

- Concurrent parcel registration, with one thread per user and per manual entry
- Real-time tracking by tracking number, city or sender
- Adjustable users, drivers, loading docks, warehouse and truck capacity, and speed
- Pause, resume and clean stop of all threads
- Demo mode comparing the same scenario **with and without synchronisation**

## Results: why synchronisation matters

The same scenario (4 users × 50 parcels, 3 drivers, 2 vehicles) is run 100 times on each version:

| Mode | Incorrect runs |
|---|---|
| WITHOUT synchronisation | **100 / 100** (for example 149 duplicate IDs, 194 parcels delivered twice, 2 lost out of 200) |
| WITH synchronisation | **0 / 100** |

The unsafe version deliberately widens the race window, so the bugs show up on every run.

![Demo mode](docs/demo.png)

## How it works

```mermaid
flowchart LR
    U1[User 1<br/>thread] -->|put| E
    U2[User 2<br/>thread] -->|put| E
    G[Counter<br/>thread] -->|put| E
    E[(Warehouse<br/>MONITOR<br/>capacity N)] -->|take| L1[Driver 1<br/>thread]
    E -->|take| L2[Driver 2<br/>thread]
    L1 -->|acquire / release| Q{{Docks<br/>SEMAPHORE}}
    L2 -->|acquire / release| Q
    Q --> D[Delivered]
```

| Shared resource | Protection |
|---|---|
| Warehouse (bounded buffer) | Monitor: `synchronized`, `wait()`, `notifyAll()` |
| Loading docks | Fair counting semaphore, released in `finally` |
| Statistics | Binary semaphore used as a mutex |
| Parcel numbers | `AtomicInteger` |
| Parcel state and location | `volatile` fields |
| User interface | Updated only by the JavaFX thread |

No deadlock: a thread never holds two locks at the same time.

## Run

Requires **Java 17 or later**.

```bash
java -jar RapidColis.jar      # ready to run, JavaFX included
mvn javafx:run                # or with Maven
```

On Windows, you can also double-click `lancer.bat`.

## Tech stack

Java 17+, JavaFX 21, `java.util.concurrent`, Maven

The detailed design choices are in the [French README](README.md) and the [report](docs/Rapport_RapidColis.pdf) (in French).
