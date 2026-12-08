package simu.model;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class Stage {
    private final int capacity;
    private final List<Show> shows;
    private final List<Customer> attendees = new ArrayList<>();
    private Show currentShow;
    private int noShowRejections;   // visitors who came when no show was on

    public Stage(int capacity, List<Show> shows) {
        if (capacity <= 0) {
            throw new IllegalArgumentException("Stage capacity must be greater than zero.");
        }

        List<Show> sorted = new ArrayList<>(shows);
        sorted.sort(Comparator.comparingDouble(Show::getStart));

        Set<String> names = new HashSet<>();
        for (int i = 0; i < sorted.size(); i++) {
            if (!names.add(sorted.get(i).getName())) {
                throw new IllegalArgumentException("Same show twice: " + sorted.get(i).getName());
            }
            // the next show has to start after the previous one has ended
            if (i > 0 && sorted.get(i).getStart() <= sorted.get(i - 1).getEnd()) {
                throw new IllegalArgumentException("Shows " + sorted.get(i - 1).getName() + " and "
                        + sorted.get(i).getName() + " overlap.");
            }
        }

        this.capacity = capacity;
        this.shows = sorted;
    }

    // Reads the stage.* settings. If there is no stage.shows list, the old
    // settings are used and the same show is repeated until the simulation ends.
    public static Stage fromConfig(FestivalConfig config, double simulationTime) {
        int capacity = config.getPositiveInt("stage.capacity");
        List<Show> shows = new ArrayList<>();

        if (config.has("stage.shows")) {
            for (String name : config.getStringList("stage.shows")) {
                shows.add(new Show(name,
                        config.getPositiveDouble("stage.show." + name + ".start"),
                        config.getPositiveDouble("stage.show." + name + ".duration")));
            }
        } else {
            double start = config.getPositiveDouble("stage.firstShowStart");
            double duration = config.getPositiveDouble("stage.showDuration");
            double breakTime = config.getPositiveDouble("stage.breakDuration");
            int number = 1;
            while (start < simulationTime) {
                shows.add(new Show("show" + number, start, duration));
                start += duration + breakTime;
                number++;
            }
        }

        return new Stage(capacity, shows);
    }

    public void startPerformance(Show show) {
        if (currentShow != null) {
            throw new IllegalStateException("Performance is already active.");
        }
        currentShow = show;
    }

    public List<Customer> endPerformance() {
        if (currentShow == null) {
            throw new IllegalStateException("No performance is active");
        }

        List<Customer> departingVisitors = new ArrayList<>(attendees);
        attendees.clear();
        currentShow.setLeft(departingVisitors.size());
        currentShow = null;
        return departingVisitors;
    }

    public boolean admit(Customer visitor, double now) {
        if (currentShow == null) {
            noShowRejections++;
            return false;
        }
        if (attendees.size() >= capacity) {
            currentShow.addTurnedAway();
            return false;
        }

        attendees.add(visitor);
        visitor.setState(VisitorState.STAGE);
        currentShow.addEntered();
        if (attendees.size() == capacity) {
            currentShow.setFullAt(now);
        }
        return true;
    }

    public List<Customer> getAttendees() {
        return new ArrayList<>(attendees);
    }

    public boolean isPerformanceActive() {
        return currentShow != null;
    }

    public Show getCurrentShow() {
        return currentShow;
    }

    // The first show that starts after the given time, or null
    public Show getNextShow(double now) {
        for (Show show : shows) {
            if (show.getStart() > now) {
                return show;
            }
        }
        return null;
    }

    public List<Show> getShows() {
        return List.copyOf(shows);
    }

    public int getAttendance() {
        return attendees.size();
    }

    public int getCapacity() {
        return capacity;
    }

    public int getNoShowRejections() {
        return noShowRejections;
    }

    public void reset() {
        attendees.clear();
        currentShow = null;
        noShowRejections = 0;
        for (Show show : shows) {
            show.resetStats();
        }
    }

    // A text table of the shows that have started
    public String report(double now) {
        StringBuilder text = new StringBuilder();
        text.append(String.format(Locale.ROOT, "Stage shows and audience (%.0f min, capacity %d)\n", now, capacity));
        text.append(String.format("%-10s %6s %6s %6s %8s %5s %8s %7s\n",
                "Show", "Start", "End", "Tried", "Entered", "Full", "Full at", "Fill %"));

        int tried = 0, entered = 0, turnedAway = 0;
        boolean stillOn = false;

        for (Show show : shows) {
            if (show.getStart() > now) {
                continue;
            }

            String end = String.format(Locale.ROOT, "%.0f", show.getEnd());
            if (show.getEnd() > now) {
                end += "*";
                stillOn = true;
            }
            String fullAt = "-";
            if (show.getFullAt() >= 0) {
                fullAt = String.format(Locale.ROOT, "%.0f", show.getFullAt());
            }
            int showTried = show.getEntered() + show.getTurnedAway();

            text.append(String.format(Locale.ROOT, "%-10s %6.0f %6s %6d %8d %5d %8s %7.1f\n",
                    show.getName(), show.getStart(), end, showTried, show.getEntered(),
                    show.getTurnedAway(), fullAt, 100.0 * show.getEntered() / capacity));

            tried += showTried;
            entered += show.getEntered();
            turnedAway += show.getTurnedAway();
        }

        text.append(String.format("%-10s %6s %6s %6d %8d %5d\n", "Total", "", "", tried, entered, turnedAway));
        text.append("Turned away when no show was on: " + noShowRejections + "\n");
        text.append("Tried = visitors who came to the stage, Full = turned away because the stage was full\n");
        text.append("Full at = time the stage became full, Fill % = entered / capacity\n");
        if (stillOn) {
            text.append("* = the show was still on when the run ended\n");
        }
        return text.toString();
    }
}
