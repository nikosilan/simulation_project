# Festival Simulator

This project starts from the course simulation framework. I have adapted it
into a foundation for our festival simulator, adding support for our ideas
about service points (entrance, bar, toilet, and stage), visitor routing, and
scheduled stage attendance. It is a framework for the team to build on, not a
finished simulator. This is a placeholder document so everyone can navigate the changes easier.

## How a run works

1. In the JavaFX screen, enter the run duration in minutes and the expected
   number of visitors. The default duration is 1,440 minutes (one day). Enter
   a delay in milliseconds to control animation speed; the speed buttons adjust
   it while the run is active.
   See
   [SimulatorGUI](src/main/java/view/SimulatorGUI.java),
   [ISimulatorUI](src/main/java/view/ISimulatorUI.java), and
   [Controller](src/main/java/controller/Controller.java).

2. The [Controller](src/main/java/controller/Controller.java) validates the
   inputs and creates the model. The expected count and duration determine the
   mean arrival interval: `duration / expected visitors`. Arrivals are
   generated randomly over the run, so the actual count can differ. A count of
   zero means no visitors arrive.
   See
   [MyEngine](src/main/java/simu/model/MyEngine.java) and
   [ArrivalProcess](src/main/java/simu/framework/ArrivalProcess.java).

3. Each arriving visitor joins the entrance queue (if the gate is open and the
   queue is not too long, see "Entrance" below). After the entrance, visitors
   choose the bar, toilet, stage, or exit using configurable routing weights.
   They can repeat activities up to the configured limit.
   See
   [Customer](src/main/java/simu/model/Customer.java),
   [VisitorState](src/main/java/simu/model/VisitorState.java), and
   [RouteOrigin](src/main/java/simu/model/RouteOrigin.java).

4. The stage has a list of shows (name, start time and duration). Visitors can
   attend only during a show and only while capacity is available. At show end,
   attendees leave and choose their next destination. If the stage is inactive
   or full, selected visitors are rerouted. The stage counts the visitors of
   every show.
   See
   [Stage](src/main/java/simu/model/Stage.java),
   [Show](src/main/java/simu/model/Show.java) and
   [EventType](src/main/java/simu/model/EventType.java).

## Simulation engine

The engine follows the course's three phases:

- **A:** advance the simulation clock to the next event.
- **B:** process scheduled events, such as arrivals and service completions.
- **C:** start services or admit stage visitors when their conditions are met;
  start services while a station has both a waiting visitor and an available
  server, and repeat C while an eligible action occurs.

The engine resets the event list and clock for each run. The festival model also
resets stage attendance, pending admissions, visitor IDs, and visitor averages.
See
[Engine](src/main/java/simu/framework/Engine.java),
[EventList](src/main/java/simu/framework/EventList.java), and
[Clock](src/main/java/simu/framework/Clock.java),
[MyEngine](src/main/java/simu/model/MyEngine.java), and
[Customer](src/main/java/simu/model/Customer.java).

## Bar inventory and product demand

The bar sells beer, cider, softdrink and water. The products and their stock
are in `config/festival.properties` (`bar.*` lines). The code is in
`BarInventory` and `BarProduct`.

- A visitor who goes to the bar chooses a product. Products with a bigger
  `demandWeight` are chosen more often. This is the demand.
- When the visitor has been served, one product is sold. If it is out of
  stock (unmet), the visitor takes another drink with the chance
  `bar.substitution.probability`, otherwise leaves without a drink (lost).
- When the stock is at or below `bar.restock.threshold` the bar orders more.
  The delivery comes after `bar.restock.delay` minutes (`BAR_RESTOCK` event) and
  adds `bar.restock.amount` units. Amount 0 = no restocking.
- For every product the bar counts demand, sold, unmet, lost, substitute sales,
  deliveries and the minutes it has been out of stock.

With the default 2 bar servers the products do not run out because the queue is
the bottleneck. With 6 bar servers beer runs out.

## Live view

The window shows the festival while the simulation runs. Every visitor is a dot
(orange = in queue, green = being served, blue = at the stage). Under the
picture are the bar's stock bars and the demand numbers. The same table is
printed to the console at the end.

`MyEngine` sends a `SimulationSnapshot` to the GUI after every step.

## Settings and tests

Edit [festival.properties](config/festival.properties) to change service-time
distributions, routing weights, visitor activity limit, and stage capacity and
shows. Set
`service.entrance.servers`, `service.bar.servers`, and
`service.toilet.servers` for the default number of parallel servers at each
station. These defaults appear in the JavaFX inputs and can be changed before
starting a run; each station has one shared waiting queue. Server counts must
be positive integers. Routing weights are relative values, not percentages.

## Entrance

The gate settings are at the top of `festival.properties`. All of them are
optional. Without them the gate is always open and there are no limits.

- `entrance.opens`: the first visitor arrives after this time (minutes).
- `entrance.closes`: after this time the new visitors are turned away. The
  visitors who are already in the queue are still served.
- `entrance.maxQueue`: a visitor who arrives when the gate queue is this long
  goes away. 0 = no limit.
- `festival.capacity`: at most this many visitors inside the festival. When it is
  full the entrance does not start to serve anyone, so the others wait in the
  gate queue until somebody leaves. 0 = no limit.

The code is in `Entrance`. `MyEngine` asks it what happens to every arriving
visitor, and the entrance service point (`ServicePoint.setStartAllowed`) only
starts a service when there is room inside.

At the end of the run the console shows how many visitors arrived, were turned
away (gate closed or queue full) and were admitted, the longest gate queue and
the most visitors inside at once. In the window the top line shows the turned
away visitors and the entrance box shows if the gate is open and how many are
inside (`inside 12/20`).

The default capacity is 20, so the gate queue grows a bit. Set it to 0 for no limit.

## Stage shows

The shows are in `festival.properties`. `stage.shows` is a list of show names
and every show has a start time and a duration (minutes), for example
`stage.show.mainact.start` and `stage.show.mainact.duration`. The shows cannot
overlap and the next one has to start after the previous one has ended. If
`stage.shows` is missing, the old settings `stage.firstShowStart`,
`stage.showDuration` and `stage.breakDuration` are used and the same show is
repeated until the simulation ends.

`MyEngine` adds a start and an end event for every show when the run starts.
At the end of the run the console shows a table of the shows that have started:
visitors who tried to enter, entered, were turned away because the stage was
full, the time the stage became full and how full it was. It also shows how many
visitors came when no show was on. The stage box in the window shows how many
are watching, the name of the show and the minutes until it ends (or until the
next show starts).

With the default settings only about 10 visitors go to a show, so the stage does
not get full. Set `stage.capacity=5` to see visitors being turned away.

[EngineTest](src/test/java/simu/framework/EngineTest.java) checks a deterministic
arrival-to-exit scenario twice, checks reset behavior and that an arrival after
closing is ignored, checks that an empty event list ends cleanly, and verifies
that two servers can serve visitors in parallel. Service-completion events
carry the visitor whose service finished. Run the tests from VS Code's Testing
view using the Java Test Runner (JUnit 5). The JUnit dependency is declared in
[pom.xml](pom.xml).

The console logs arrivals, stage entry/exit, and completed
visitor times and average stay ([Customer](src/main/java/simu/model/Customer.java),
[MyEngine](src/main/java/simu/model/MyEngine.java)). Service-point wait statistics are printed to the console at the end of a run;
the bar inventory report is described above.
