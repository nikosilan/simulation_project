package simu.model;

import controller.IControllerMtoV;
import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import java.io.FileReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyEngineEntranceTest {

    private static class CapturingController implements IControllerMtoV {
        final List<SimulationSnapshot> snapshots = new ArrayList<>();

        @Override
        public void showEndTime(double time) {}

        @Override
        public void visualiseCustomer() {}

        @Override
        public void updateView(SimulationSnapshot snapshot) {
            snapshots.add(snapshot);
        }
    }

    // the normal config with some settings changed
    private static FestivalConfig config(String... keysAndValues) throws Exception {
        Properties properties = new Properties();
        try (FileReader reader = new FileReader("config/festival.properties")) {
            properties.load(reader);
        }
        for (int i = 0; i < keysAndValues.length; i += 2) {
            properties.setProperty(keysAndValues[i], keysAndValues[i + 1]);
        }
        return FestivalConfig.fromProperties(properties);
    }

    private static MyEngine run(CapturingController controller, FestivalConfig config, double time,
                                int visitors, int entranceServers) throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        MyEngine engine = new MyEngine(controller, config, time, visitors, entranceServers, 3, 3);
        engine.setSimulationTime(time);
        engine.setDelay(0);
        engine.run();
        return engine;
    }

    private static int waitingAtGate(SimulationSnapshot snapshot) {
        int count = 0;
        for (SimulationSnapshot.VisitorDot visitor : snapshot.visitors()) {
            if (visitor.zone() == SimulationSnapshot.Zone.ENTRANCE && visitor.waiting()) {
                count++;
            }
        }
        return count;
    }

    @Test
    void visitorsAreNotInsideMoreThanTheCapacity() throws Exception {
        CapturingController controller = new CapturingController();
        MyEngine engine = run(controller, config("festival.capacity", "15", "entrance.closes", "5000"), 600, 400, 2);

        boolean gateQueueGrew = false;
        for (SimulationSnapshot snapshot : controller.snapshots) {
            // everyone who is not waiting in the gate queue is inside
            int inside = snapshot.visitors().size() - waitingAtGate(snapshot);
            assertTrue(inside <= 15);
            assertEquals(inside, snapshot.inside());
            if (waitingAtGate(snapshot) > 0) {
                gateQueueGrew = true;
            }
        }

        assertTrue(engine.getEntrance().getPeakInside() <= 15);
        assertTrue(gateQueueGrew);
    }

    @Test
    void nobodyArrivesBeforeTheGateOpens() throws Exception {
        CapturingController controller = new CapturingController();
        run(controller, config("entrance.opens", "100"), 600, 300, 2);

        for (SimulationSnapshot snapshot : controller.snapshots) {
            if (snapshot.time() < 100) {
                assertEquals(0, snapshot.arrived());
            }
        }
        SimulationSnapshot last = controller.snapshots.get(controller.snapshots.size() - 1);
        assertTrue(last.arrived() > 0);
    }

    @Test
    void visitorsAfterClosingAreTurnedAwayAndNobodyNewGetsIn() throws Exception {
        CapturingController controller = new CapturingController();
        MyEngine engine = run(controller, config("entrance.closes", "200"), 600, 400, 2);

        SimulationSnapshot atClosing = null;
        for (SimulationSnapshot snapshot : controller.snapshots) {
            if (atClosing == null && snapshot.time() >= 200) {
                atClosing = snapshot;
            }
        }
        SimulationSnapshot last = controller.snapshots.get(controller.snapshots.size() - 1);

        // the visitors who got in line stay the same after the gate has closed
        assertEquals(atClosing.arrived() - atClosing.turnedAway(), last.arrived() - last.turnedAway());
        assertTrue(engine.getEntrance().getTurnedAwayClosed() > 0);
        assertEquals(0, engine.getEntrance().getTurnedAwayQueue());
    }

    @Test
    void longGateQueueTurnsVisitorsAway() throws Exception {
        CapturingController controller = new CapturingController();
        MyEngine engine = run(controller, config("entrance.maxQueue", "3", "entrance.closes", "5000"), 600, 600, 1);

        for (SimulationSnapshot snapshot : controller.snapshots) {
            assertTrue(waitingAtGate(snapshot) <= 3);
        }
        assertTrue(engine.getEntrance().getTurnedAwayQueue() > 0);
    }

    @Test
    void everyArrivalIsCountedOnce() throws Exception {
        CapturingController controller = new CapturingController();
        MyEngine engine = run(controller,
                config("festival.capacity", "30", "entrance.maxQueue", "10", "entrance.closes", "400"), 600, 500, 2);

        SimulationSnapshot last = controller.snapshots.get(controller.snapshots.size() - 1);
        int atGate = 0;
        for (SimulationSnapshot.VisitorDot visitor : last.visitors()) {
            if (visitor.zone() == SimulationSnapshot.Zone.ENTRANCE) {
                atGate++;
            }
        }
        // those still being served at the gate have not been admitted yet
        Entrance entrance = engine.getEntrance();
        assertEquals(entrance.getArrived(), entrance.getTurnedAway() + entrance.getAdmitted() + atGate);
        assertEquals(entrance.getArrived(), last.arrived());
        assertTrue(entrance.getTurnedAway() > 0);
    }

    @Test
    void theOldBehaviourIsTheSameWithoutAnyGateSettings() throws Exception {
        CapturingController controller = new CapturingController();
        MyEngine engine = run(controller, config("entrance.closes", "", "entrance.opens", "",
                "entrance.maxQueue", "", "festival.capacity", ""), 600, 300, 2);

        assertEquals(0, engine.getEntrance().getTurnedAway());
        assertEquals(0, engine.getEntrance().getFestivalCapacity());
        assertTrue(engine.getEntrance().getArrived() > 0);
    }
}
