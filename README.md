# Smart Airport Baggage & Flight Dispatch

WIA1002 Data Structure · Group 1

A Java simulation of passenger check-in, baggage routing and flight dispatch. Flights compete for gates by priority and departure time. Bags follow the fastest route to the gate and enter the aircraft hold in check-in order.

## Run

Open the repository root in Apache NetBeans and choose **Run Project**. The default configuration opens the desktop console with sample data. Select **Terminal** for the interactive text menu or **Replay** for a scripted run.

With a JDK that supports Java 8 and Apache Ant, run these commands from the repository root.

```sh
ant test
ant replay
ant run
```

To run without an IDE or Ant, compile the application and start the console.

```sh
mkdir out
javac -encoding UTF-8 -d out src/*.java
java -cp out Main --demo
```

Omit `--demo` to start with only the baggage hall. Use `--script examples/demo.txt` to replay the sample.

## Try it

Enter each command at the main prompt of a fresh demo.

```text
assign
gates
route|MH201
load|MH201
track|P2-1
auto
stats
```

MH201 uses gate A1. Its bags travel through Belt in five seconds. The final report shows three departures, five routed bags and an average trip of 5.20 seconds.

Use `undo` to reverse the last change. Menu options 15 and 16 save and open a session. Choose a new file name when saving. Option 11 exits the menu.

The project uses a custom linked list, queues, stacks, a binary heap, a hash table and a weighted graph. It requires no external libraries.
