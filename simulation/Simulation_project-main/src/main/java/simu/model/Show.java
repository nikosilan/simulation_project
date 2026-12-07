package simu.model;

// A performance on the stage
public class Show {
    private final String name;
    private final double start;
    private final double duration;

    private int entered;
    private int turnedAway;   // stage was full
    private int left;
    private double fullAt = -1;   // -1 = never full

    public Show(String name, double start, double duration) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Show name cannot be empty.");
        }
        if (start <= 0 || duration <= 0) {
            throw new IllegalArgumentException("Start and duration of " + name + " must be greater than zero.");
        }
        this.name = name;
        this.start = start;
        this.duration = duration;
    }

    public String getName() { return name; }
    public double getStart() { return start; }
    public double getDuration() { return duration; }
    public double getEnd() { return start + duration; }
    public int getEntered() { return entered; }
    public int getTurnedAway() { return turnedAway; }
    public int getLeft() { return left; }
    public double getFullAt() { return fullAt; }

    void addEntered() {
        entered++;
    }

    void addTurnedAway() {
        turnedAway++;
    }

    void setFullAt(double time) {
        fullAt = time;
    }

    void setLeft(int left) {
        this.left = left;
    }

    void resetStats() {
        entered = 0;
        turnedAway = 0;
        left = 0;
        fullAt = -1;
    }
}
