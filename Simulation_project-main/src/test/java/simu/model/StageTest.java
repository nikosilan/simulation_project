package simu.model;

import org.junit.jupiter.api.Test;
import simu.framework.Trace;

import java.util.List;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StageTest {

    private static Customer newVisitor() {
        Trace.setTraceLevel(Trace.Level.ERR);
        return new Customer();
    }

    private static Stage stage(int capacity, Show... shows) {
        return new Stage(capacity, List.of(shows));
    }

    @Test
    void visitorsCanOnlyEnterDuringAShow() {
        Show band = new Show("band", 10, 30);
        Stage stage = stage(5, band);
        Customer visitor = newVisitor();

        assertFalse(stage.admit(visitor, 5));
        assertEquals(1, stage.getNoShowRejections());

        stage.startPerformance(band);
        assertTrue(stage.admit(visitor, 10));
        assertEquals(VisitorState.STAGE, visitor.getState());
        assertEquals(1, stage.getAttendance());

        List<Customer> leaving = stage.endPerformance();
        assertEquals(1, leaving.size());
        assertEquals(0, stage.getAttendance());
        assertFalse(stage.admit(newVisitor(), 45));
    }

    @Test
    void stageStopsAdmittingWhenFull() {
        Show band = new Show("band", 10, 30);
        Stage stage = stage(2, band);
        stage.startPerformance(band);

        assertTrue(stage.admit(newVisitor(), 11));
        assertTrue(stage.admit(newVisitor(), 12));
        assertFalse(stage.admit(newVisitor(), 13));

        assertEquals(2, stage.getAttendance());
        assertEquals(2, band.getEntered());
        assertEquals(1, band.getTurnedAway());
        assertEquals(12.0, band.getFullAt(), 1e-9);
    }

    @Test
    void endingAShowCountsWhoLeft() {
        Show band = new Show("band", 10, 30);
        Stage stage = stage(5, band);
        stage.startPerformance(band);
        stage.admit(newVisitor(), 11);
        stage.admit(newVisitor(), 12);

        stage.endPerformance();

        assertEquals(2, band.getEntered());
        assertEquals(2, band.getLeft());
        assertEquals(-1.0, band.getFullAt(), 1e-9);
    }

    @Test
    void startAndEndAreChecked() {
        Show band = new Show("band", 10, 30);
        Stage stage = stage(5, band);

        assertThrows(IllegalStateException.class, () -> stage.endPerformance());
        stage.startPerformance(band);
        assertThrows(IllegalStateException.class, () -> stage.startPerformance(band));
    }

    @Test
    void resetClearsAudienceAndStats() {
        Show band = new Show("band", 10, 30);
        Stage stage = stage(1, band);
        stage.admit(newVisitor(), 1);
        stage.startPerformance(band);
        stage.admit(newVisitor(), 11);
        stage.admit(newVisitor(), 12);

        stage.reset();

        assertEquals(0, stage.getAttendance());
        assertFalse(stage.isPerformanceActive());
        assertEquals(0, stage.getNoShowRejections());
        assertEquals(0, band.getEntered());
        assertEquals(0, band.getTurnedAway());
    }

    @Test
    void showsAreSortedAndNextShowIsFound() {
        Show late = new Show("late", 100, 20);
        Show early = new Show("early", 10, 20);
        Stage stage = stage(5, late, early);

        assertSame(early, stage.getShows().get(0));
        assertSame(early, stage.getNextShow(0));
        assertSame(late, stage.getNextShow(10));
        assertSame(late, stage.getNextShow(30));
        assertNull(stage.getNextShow(100));
    }

    @Test
    void overlappingOrTouchingShowsAreRejected() {
        Show first = new Show("first", 10, 30);

        assertThrows(IllegalArgumentException.class, () -> stage(5, first, new Show("second", 39, 10)));
        assertThrows(IllegalArgumentException.class, () -> stage(5, first, new Show("second", 40, 10)));
        assertThrows(IllegalArgumentException.class, () -> stage(5, first, new Show("first", 80, 10)));
        assertThrows(IllegalArgumentException.class, () -> stage(0, first));
    }

    @Test
    void wrongShowValuesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Show("", 10, 30));
        assertThrows(IllegalArgumentException.class, () -> new Show("band", 0, 30));
        assertThrows(IllegalArgumentException.class, () -> new Show("band", 10, 0));
    }

    private static Properties baseProperties() {
        Properties properties = new Properties();
        properties.setProperty("stage.capacity", "50");
        return properties;
    }

    @Test
    void showsAreReadFromTheShowList() {
        Properties properties = baseProperties();
        properties.setProperty("stage.shows", "one, two");
        properties.setProperty("stage.show.one.start", "20");
        properties.setProperty("stage.show.one.duration", "30");
        properties.setProperty("stage.show.two.start", "100");
        properties.setProperty("stage.show.two.duration", "45");

        Stage stage = Stage.fromConfig(FestivalConfig.fromProperties(properties), 500);

        assertEquals(2, stage.getShows().size());
        assertEquals("one", stage.getShows().get(0).getName());
        assertEquals(50.0, stage.getShows().get(0).getEnd(), 1e-9);
        assertEquals(145.0, stage.getShows().get(1).getEnd(), 1e-9);
        assertEquals(50, stage.getCapacity());
    }

    @Test
    void oldSettingsRepeatTheShowUntilTheSimulationEnds() {
        Properties properties = baseProperties();
        properties.setProperty("stage.firstShowStart", "10");
        properties.setProperty("stage.showDuration", "20");
        properties.setProperty("stage.breakDuration", "10");

        Stage stage = Stage.fromConfig(FestivalConfig.fromProperties(properties), 100);

        // shows start at 10, 40 and 70
        assertEquals(3, stage.getShows().size());
        assertEquals("show1", stage.getShows().get(0).getName());
        assertEquals(40.0, stage.getShows().get(1).getStart(), 1e-9);
        assertEquals(90.0, stage.getShows().get(2).getEnd(), 1e-9);
    }

    @Test
    void missingShowSettingsAreReported() {
        Properties properties = baseProperties();
        properties.setProperty("stage.shows", "one");

        assertThrows(IllegalArgumentException.class,
                () -> Stage.fromConfig(FestivalConfig.fromProperties(properties), 100));
    }

    @Test
    void reportListsStartedShowsOnly() {
        Show first = new Show("first", 10, 30);
        Show second = new Show("second", 100, 30);
        Stage stage = stage(5, first, second);
        stage.startPerformance(first);
        stage.admit(newVisitor(), 11);
        stage.endPerformance();

        String report = stage.report(60);

        assertTrue(report.contains("first"));
        assertFalse(report.contains("second"));
        assertTrue(report.contains("Total"));
    }
}
