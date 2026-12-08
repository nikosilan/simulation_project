package simu.model;

import org.junit.jupiter.api.Test;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EntranceTest {

    @Test
    void gateIsOnlyOpenBetweenOpeningAndClosing() {
        Entrance entrance = new Entrance(10, 100, 0, 0);

        assertFalse(entrance.isOpen(5));
        assertTrue(entrance.isOpen(10));
        assertTrue(entrance.isOpen(99.9));
        assertFalse(entrance.isOpen(100));
    }

    @Test
    void gateWithoutClosingTimeStaysOpen() {
        Entrance entrance = new Entrance(0, -1, 0, 0);

        assertTrue(entrance.isOpen(0));
        assertTrue(entrance.isOpen(100000));
    }

    @Test
    void visitorsAreTurnedAwayWhenTheGateIsClosed() {
        Entrance entrance = new Entrance(10, 100, 0, 0);

        assertFalse(entrance.arrive(5, 0));
        assertTrue(entrance.arrive(50, 0));
        assertFalse(entrance.arrive(120, 0));

        assertEquals(3, entrance.getArrived());
        assertEquals(2, entrance.getTurnedAwayClosed());
        assertEquals(0, entrance.getTurnedAwayQueue());
    }

    @Test
    void visitorsAreTurnedAwayWhenTheQueueIsFull() {
        Entrance entrance = new Entrance(0, -1, 3, 0);

        assertTrue(entrance.arrive(1, 2));
        assertFalse(entrance.arrive(2, 3));
        assertFalse(entrance.arrive(3, 5));

        assertEquals(2, entrance.getTurnedAwayQueue());
        assertEquals(2, entrance.getTurnedAway());
    }

    @Test
    void queueWithoutLimitTakesEveryone() {
        Entrance entrance = new Entrance(0, -1, 0, 0);

        assertTrue(entrance.arrive(1, 100000));
    }

    @Test
    void festivalCapacityLimitsTheVisitorsInside() {
        Entrance entrance = new Entrance(0, -1, 0, 50);

        assertTrue(entrance.hasRoom(49));
        assertFalse(entrance.hasRoom(50));
        assertTrue(new Entrance(0, -1, 0, 0).hasRoom(1000000));
    }

    @Test
    void peaksAndCountersAreCountedAndReset() {
        Entrance entrance = new Entrance(0, -1, 0, 0);
        entrance.arrive(1, 0);
        entrance.admit();
        entrance.updatePeaks(3, 10);
        entrance.updatePeaks(2, 15);

        assertEquals(1, entrance.getAdmitted());
        assertEquals(3, entrance.getPeakQueue());
        assertEquals(15, entrance.getPeakInside());

        entrance.reset();

        assertEquals(0, entrance.getArrived());
        assertEquals(0, entrance.getAdmitted());
        assertEquals(0, entrance.getPeakQueue());
        assertEquals(0, entrance.getPeakInside());
    }

    @Test
    void wrongSettingsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> new Entrance(-1, -1, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Entrance(10, 10, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Entrance(10, 5, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new Entrance(0, -1, -1, 0));
        assertThrows(IllegalArgumentException.class, () -> new Entrance(0, -1, 0, -1));
    }

    @Test
    void settingsAreOptionalInTheConfig() {
        Entrance entrance = Entrance.fromConfig(FestivalConfig.fromProperties(new Properties()));

        assertEquals(0.0, entrance.getOpens(), 1e-9);
        assertEquals(-1.0, entrance.getCloses(), 1e-9);
        assertEquals(0, entrance.getMaxQueue());
        assertEquals(0, entrance.getFestivalCapacity());
    }

    @Test
    void settingsAreReadFromTheConfig() {
        Properties properties = new Properties();
        properties.setProperty("entrance.opens", "30");
        properties.setProperty("entrance.closes", "900");
        properties.setProperty("entrance.maxQueue", "40");
        properties.setProperty("festival.capacity", "250");

        Entrance entrance = Entrance.fromConfig(FestivalConfig.fromProperties(properties));

        assertEquals(30.0, entrance.getOpens(), 1e-9);
        assertEquals(900.0, entrance.getCloses(), 1e-9);
        assertEquals(40, entrance.getMaxQueue());
        assertEquals(250, entrance.getFestivalCapacity());
    }

    @Test
    void wrongConfigValuesAreRejected() {
        Properties properties = new Properties();
        properties.setProperty("entrance.opens", "-5");

        assertThrows(IllegalArgumentException.class,
                () -> Entrance.fromConfig(FestivalConfig.fromProperties(properties)));
    }

    @Test
    void reportShowsTheNumbers() {
        Entrance entrance = new Entrance(0, 100, 5, 20);
        entrance.arrive(1, 0);
        entrance.arrive(200, 0);

        String report = entrance.report(300, 0);

        assertTrue(report.contains("Arrived: 2"));
        assertTrue(report.contains("Turned away: 1"));
        assertTrue(report.contains("closes at 100"));
    }
}
