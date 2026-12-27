# Group1-Smart-Airport

**WIA1002 Data Structure, Group 1, Semester I 2026/2027**

This Java simulation models airport baggage handling and flight dispatch. See which flight gets the next available gate, find the fastest route for its bags and track each tag through delivery. The Swing window and terminal share the same commands.

## Baggage and flight workflow

```mermaid
flowchart LR
    A["Register flight"] --> B["Check in and tag bags"]
    B --> C["Assign gate"]
    C --> D["Route bags"]
    D --> E["Load hold"]
    E --> F["Depart and free gate"]
    E -->|Unload| D2["At gate"]
    D2 -->|Reload| E
    classDef gate fill:#d6f4ef,stroke:#007c78,color:#10263d
    class C,F gate
```

## Quick start

In Apache NetBeans, open the repository root and choose **Run Project**. The default configuration launches the desktop demo. Choose **Terminal** for the text menu or **Replay** for the [44-command demonstration](examples/demo.txt).

From a shell with a JDK installed, run these commands in the repository root. No external Java libraries are required.

```sh
mkdir -p out
javac -encoding UTF-8 -d out src/*.java
java -cp out Main --demo
```

Omit `--demo` to start with only the baggage hall. To run a script, replace it with `--script examples/demo.txt`.

### Follow bag P2-1

Enter one command at a time at the main prompt of a fresh demo.

```text
assign
gates
route|MH201
track|P2-1
load|MH201
track|P2-1
auto
track|P2-1
stats
```

MH201 gets gate **A1**. Its bags take **5 seconds** via Belt, compared with 9 seconds on the direct route. The three queries show P2-1 at the gate, in the hold and in the delivery archive. The final statistics show **3 departures, 5 routed bags and a 5.20-second mean trip**.

Try `undo` followed by `gates`. The entire automatic dispatch reverses in one step and MH201 holds A1 again.

## Menu

| Task | Options |
|---|---|
| Set up the airport | **1** Edit the map, inspect neighbours, traverse the graph or find a path. **12** Register a flight. |
| Handle passengers | **2** Check in a passenger and issue bag tags. **8** Remove a passenger or cancel a flight. |
| Inspect operations | **3** View flights, passengers, baggage and dispatch order. **3 → 7** shows gate occupancy, waiting flights and the busiest gates by departures. |
| Search | **10** Find a passenger, flight, manifest or status. **10 → 6** locates a bag by its full tag. |
| Dispatch manually | **4** Assign the next eligible flight. **5** Route bags. **6** Load or unload. **7** Depart and release the gate. |
| Finish and review | **14** Dispatch all active flights. **13** Show statistics. **9** Undo the last change. |
| Manage a session | **15** Save to a new file. **16** Open a session and reset undo history. **11** Exit. |

## Implementation framework

```mermaid
flowchart TB
    W["ConsoleView · Swing"] --> M["Main · menu and scripts"]
    K["Main.Keyboard · terminal"] --> M
    M --> A["Airport · commands and session"]
    A --> H["Lifo · undo and command history"]
    A --> T["Terminal · airport operations"]
    T --> P["Dictionary · passengers, flights and gates"]
    T --> F["Flight · baggage handling"]
    T --> R["RouteMap · weighted routes"]
    T -->|Dispatch| Q["MinHeap"]
    R -->|Shortest path| Q
    P --> X["Passenger"]
    F --> B["Baggage"]
    F --> C["Fifo queues and Lifo stack"]
    C --> L["LinkedList"]
    classDef control fill:#10263d,stroke:#10263d,color:#ffffff
    classDef structure fill:#d6f4ef,stroke:#007c78,color:#10263d
    class M,A,T control
    class P,Q,C,L,H structure
```

[ConsoleView](src/ConsoleView.java) supplies window input to [Main](src/Main.java). [Airport](src/Airport.java) answers queries directly and applies edits to a working copy of [Terminal](src/Terminal.java). A failed edit leaves the current session intact. Up to 20 successful changes can be undone.

Each [Passenger](src/Passenger.java) has a flight number. Each [Flight](src/Flight.java) keeps separate hall and gate queues, a hold and a delivery archive. A [Baggage](src/Baggage.java) record keeps the same tag as its status changes from `Waiting` to `Loaded` to `Delivered`.

### Six custom data structures

| Implementation | Role |
|---|---|
| [LinkedList](src/LinkedList.java) | Stores queue and stack nodes, delivery records and paths. |
| [Fifo](src/Fifo.java) | Preserves check-in order as bags move from the hall to the gate. |
| [Lifo](src/Lifo.java) | Unloads the last bag first and stores previous terminal states for undo. |
| [MinHeap](src/MinHeap.java) | Ranks flights by priority, departure time and registration order. A separate heap ranks route candidates by elapsed time. |
| [Dictionary](src/Dictionary.java) | Uses chained hash buckets for lookups and preserves insertion order for listings. |
| [RouteMap](src/RouteMap.java) | Stores two-way routes with positive travel times. Breadth-first search lists reachable locations. Dijkstra's algorithm minimises travel time. |

Urgent flights (1) take precedence over normal flights (2). If the requested gate is busy, the dispatcher sets that flight aside and returns it to the waiting heap after checking the other candidates. Automatic dispatch completes boarding flights in priority order before processing waiting flights.

## Tests and replay

Use Apache Ant with a JDK that supports Java 8 compilation.

```sh
ant test
ant replay
```

Use `ant run` to launch the desktop demo. The [six test suites](test/) cover the data structures, hash collisions, shortest paths, airport operations, saved sessions and menu input. Use menu **16** with [examples/initial.txt](examples/initial.txt) to restore the sample airport.
