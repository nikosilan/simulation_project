package simu.model;

import controller.IControllerMtoV;
import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MyEngineStageTest {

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

    private static int stageVisitors(SimulationSnapshot snapshot) {
        int count = 0;
        for (SimulationSnapshot.VisitorDot visitor : snapshot.visitors()) {
            if (visitor.zone() == SimulationSnapshot.Zone.STAGE) {
                count++;
            }
        }
        return count;
    }

    @Test
    void audienceStaysInsideTheShowsAndTheCapacity() throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        CapturingController controller = new CapturingController();
        MyEngine engine = new MyEngine(controller, FestivalConfig.load(), 1000.0, 500, 2, 4, 3);
        engine.setSimulationTime(1000.0);
        engine.setDelay(0);

        engine.run();

        Stage stage = engine.getStage();
        for (SimulationSnapshot snapshot : controller.snapshots) {
            int onStage = stageVisitors(snapshot);
            assertTrue(onStage <= stage.getCapacity());
            // nobody is on the stage between the shows
            if (!snapshot.showOn()) {
                assertEquals(0, onStage);
            }
        }

        int entered = 0;
        int left = 0;
        for (Show show : stage.getShows()) {
            if (show.getEnd() <= 1000.0) {
                // a show that is over has sent everyone out
                assertEquals(show.getEntered(), show.getLeft(), show.getName());
            }
            assertTrue(show.getEntered() <= stage.getCapacity());
            entered += show.getEntered();
            left += show.getLeft();
        }

        // everyone who went in has come out, except the ones still there at the end
        assertEquals(entered - left, stage.getAttendance());
        assertTrue(entered > 0);
    }

    @Test
    void showsStartAndEndAtTheirTimes() throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        CapturingController controller = new CapturingController();
        MyEngine engine = new MyEngine(controller, FestivalConfig.load(), 1000.0, 300, 2, 4, 3);
        engine.setSimulationTime(1000.0);
        engine.setDelay(0);

        engine.run();

        // the show name in the snapshots is the one that is on at that time
        List<Show> shows = engine.getStage().getShows();
        for (SimulationSnapshot snapshot : controller.snapshots) {
            if (snapshot.showOn()) {
                Show on = null;
                for (Show show : shows) {
                    if (show.getName().equals(snapshot.showName())) {
                        on = show;
                    }
                }
                assertTrue(on != null);
                assertTrue(snapshot.time() >= on.getStart() && snapshot.time() < on.getEnd());
            }
        }
    }

    @Test
    void twoRunsGiveTheSameStageNumbersAfterReset() throws Exception {
        Trace.setTraceLevel(Trace.Level.ERR);
        MyEngine engine = new MyEngine(new CapturingController(), FestivalConfig.load(), 400.0, 200, 2, 3, 3);
        engine.setSimulationTime(400.0);
        engine.setDelay(0);

        engine.run();
        engine.run();

        Stage stage = engine.getStage();
        int entered = 0;
        int left = 0;
        for (Show show : stage.getShows()) {
            entered += show.getEntered();
            left += show.getLeft();
        }
        // the numbers of the first run are not left over
        assertEquals(entered - left, stage.getAttendance());
    }
}
