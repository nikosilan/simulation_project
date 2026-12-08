package simu.model;

import java.util.Locale;

// The festival gate: opening hours, the limit for the queue and for the visitors inside
public class Entrance {
    private final double opens;
    private final double closes;          // -1 = the gate never closes
    private final int maxQueue;           // 0 = no limit
    private final int festivalCapacity;   // 0 = no limit

    private int arrived;
    private int turnedAwayClosed;
    private int turnedAwayQueue;
    private int admitted;
    private int peakQueue;
    private int peakInside;

    public Entrance(double opens, double closes, int maxQueue, int festivalCapacity) {
        if (opens < 0) {
            throw new IllegalArgumentException("The gate cannot open before the start.");
        }
        if (closes >= 0 && closes <= opens) {
            throw new IllegalArgumentException("The gate has to close after it opens.");
        }
        if (maxQueue < 0 || festivalCapacity < 0) {
            throw new IllegalArgumentException("Queue limit and festival capacity cannot be negative.");
        }
        this.opens = opens;
        this.closes = closes;
        this.maxQueue = maxQueue;
        this.festivalCapacity = festivalCapacity;
    }

    // All the settings are optional. Without them the gate is always open and there are no limits.
    public static Entrance fromConfig(FestivalConfig config) {
        double opens = 0;
        if (config.has("entrance.opens")) {
            opens = config.getNonNegativeDouble("entrance.opens");
        }
        double closes = -1;
        if (config.has("entrance.closes")) {
            closes = config.getPositiveDouble("entrance.closes");
        }
        int maxQueue = 0;
        if (config.has("entrance.maxQueue")) {
            maxQueue = config.getNonNegativeInt("entrance.maxQueue");
        }
        int capacity = 0;
        if (config.has("festival.capacity")) {
            capacity = config.getNonNegativeInt("festival.capacity");
        }
        return new Entrance(opens, closes, maxQueue, capacity);
    }

    public boolean isOpen(double now) {
        return now >= opens && (closes < 0 || now < closes);
    }

    // A visitor comes to the gate. Returns true if the visitor joins the queue.
    public boolean arrive(double now, int queueLength) {
        arrived++;
        if (!isOpen(now)) {
            turnedAwayClosed++;
            return false;
        }
        if (maxQueue > 0 && queueLength >= maxQueue) {
            turnedAwayQueue++;
            return false;
        }
        return true;
    }

    // True if one more visitor fits into the festival
    public boolean hasRoom(int inside) {
        return festivalCapacity == 0 || inside < festivalCapacity;
    }

    public void admit() {
        admitted++;
    }

    public void updatePeaks(int queueLength, int inside) {
        peakQueue = Math.max(peakQueue, queueLength);
        peakInside = Math.max(peakInside, inside);
    }

    public void reset() {
        arrived = 0;
        turnedAwayClosed = 0;
        turnedAwayQueue = 0;
        admitted = 0;
        peakQueue = 0;
        peakInside = 0;
    }

    public double getOpens() { return opens; }
    public double getCloses() { return closes; }
    public int getMaxQueue() { return maxQueue; }
    public int getFestivalCapacity() { return festivalCapacity; }
    public int getArrived() { return arrived; }
    public int getTurnedAwayClosed() { return turnedAwayClosed; }
    public int getTurnedAwayQueue() { return turnedAwayQueue; }
    public int getTurnedAway() { return turnedAwayClosed + turnedAwayQueue; }
    public int getAdmitted() { return admitted; }
    public int getPeakQueue() { return peakQueue; }
    public int getPeakInside() { return peakInside; }

    // waiting = visitors still at the gate (in the queue or being served)
    public String report(double now, int waiting) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "Entrance and arrivals (%.0f min)\n", now));

        String closing = "never closes";
        if (closes >= 0) {
            closing = String.format(Locale.ROOT, "closes at %.0f", closes);
        }
        text.append(String.format(Locale.ROOT, "Gate: opens at %.0f, %s\n", opens, closing));
        text.append("Queue limit: " + (maxQueue == 0 ? "none" : String.valueOf(maxQueue)) + ", festival capacity: "
                + (festivalCapacity == 0 ? "none" : String.valueOf(festivalCapacity)) + "\n");

        text.append("Arrived: " + arrived + "\n");
        text.append("Turned away: " + getTurnedAway() + " (gate closed " + turnedAwayClosed
                + ", queue full " + turnedAwayQueue + ")\n");
        text.append("Admitted: " + admitted + ", still at the gate: " + waiting + "\n");
        text.append("Longest queue: " + peakQueue + ", most visitors inside at once: " + peakInside + "\n");
        return text.toString();
    }
}
