package simu.model;

import java.util.List;

// The state of the festival at one moment
public record SimulationSnapshot(
        double time,
        int arrived,          // everyone who came to the gate
        int turnedAway,
        int exited,
        List<VisitorDot> visitors,
        int[] capacity,   // servers of the entrance, bar and toilet + stage capacity
        boolean gateOpen,
        int inside,             // visitors inside the festival (not in the gate queue)
        int festivalCapacity,   // 0 = no limit
        boolean showOn,
        String showName,      // the show that is on, or the next one (empty = no more shows)
        double showMinutes,   // minutes until the show ends / the next one starts
        List<ProductInfo> products,
        String barSummary) {

    public enum Zone { ENTRANCE, BAR, TOILET, STAGE }

    // the visitors are in queue order
    public record VisitorDot(int id, Zone zone, boolean waiting) {}

    public record ProductInfo(String name, int stock, int startStock, int demand, int sold, int unmet,
                              int lost, int substituted, double outOfStockTime, double firstStockout,
                              int deliveries, boolean orderPending) {}
}
