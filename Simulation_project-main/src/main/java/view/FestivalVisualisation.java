package view;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import simu.model.SimulationSnapshot;
import simu.model.SimulationSnapshot.VisitorDot;
import simu.model.SimulationSnapshot.Zone;

// Draws the festival: every visitor is a dot
public class FestivalVisualisation extends Canvas implements IVisualisation {

    private static final int BOX_W = 290;
    private static final int BOX_H = 180;
    private static final int TOP = 44;
    private static final int DOT = 7;
    private static final int STEP = 10;
    private static final int SERVER_W = 60;

    private static final int QUEUE_PER_ROW = 20;
    private static final int QUEUE_ROWS = 14;
    private static final int STAGE_PER_ROW = 27;

    private static class Dot {
        double x, y;
        double targetX, targetY;
        Color color;
        boolean seen;
        boolean leaving;
    }

    // intro: when the simulation starts the boxes are launched as fireworks and appear when they explode
    private static class Spark {
        double x, y, vx, vy;
        double life = 1.0;
        Color color;
    }

    private static final String[] BOX_NAMES = {"Entrance", "Bar", "Toilet", "Stage"};
    private static final double ROCKET_SECONDS = 1.1;
    private static final double LAUNCH_GAP = 0.35;       // seconds between the rockets
    private static final double FADE_SECONDS = 0.4;      // how fast the box fades in after the explosion
    private static final int SPARKS_PER_ROCKET = 45;
    private static final double SPARK_SECONDS = 1.1;
    private static final double GRAVITY = 90;
    private static final Color[] FIREWORK_COLORS = {
            Color.CRIMSON, Color.DARKORANGE, Color.GOLD, Color.DEEPPINK,
            Color.DARKVIOLET, Color.DODGERBLUE, Color.LIMEGREEN, Color.DARKTURQUOISE
    };

    private final boolean[] boxShown = {true, true, true, true};
    private final long[] launchAt = new long[4];
    private final double[] launchX = new double[4];
    private final long[] shownAt = new long[4];
    private final List<Spark> sparks = new ArrayList<>();
    private final Random random = new Random();
    private long lastNow = 0;

    private GraphicsContext gc;
    private Map<Integer, Dot> dots = new HashMap<>();
    private SimulationSnapshot snapshot;
    private boolean redraw = true;

    private int[] queueCount = new int[4];
    private int[] servingCount = new int[4];

    public FestivalVisualisation(int w, int h) {
        super(w, h);
        gc = getGraphicsContext2D();
        draw();

        new AnimationTimer() {
            @Override
            public void handle(long now) {
                double dt = lastNow == 0 ? 0 : (now - lastNow) / 1e9;
                lastNow = now;
                updateFireworks(now, dt);
                moveDots();
                if (redraw) {
                    draw();
                    redraw = false;
                }
            }
        }.start();
    }

    @Override
    public void clearDisplay() {
        dots.clear();
        sparks.clear();
        snapshot = null;
        startIntro();
        queueCount = new int[4];
        servingCount = new int[4];
        redraw = true;
    }

    @Override
    public void newCustomer() {
        // not used
    }

    @Override
    public void showSnapshot(SimulationSnapshot newSnapshot) {
        snapshot = newSnapshot;
        queueCount = new int[4];
        servingCount = new int[4];

        for (Dot dot : dots.values()) {
            dot.seen = false;
        }

        for (VisitorDot visitor : newSnapshot.visitors()) {
            int zone = visitor.zone().ordinal();

            int place;
            if (visitor.waiting()) {
                place = queueCount[zone];
                queueCount[zone]++;
            } else {
                place = servingCount[zone];
                servingCount[zone]++;
            }

            Dot dot = dots.get(visitor.id());
            if (dot == null) {
                dot = new Dot();
                dot.x = -DOT;
                dot.y = TOP + BOX_H / 2;
                dots.put(visitor.id(), dot);
            }
            dot.seen = true;
            dot.leaving = false;
            dot.color = chooseColor(visitor);
            setTarget(dot, visitor, place);
        }

        // visitors that have left walk out to the left
        for (Dot dot : dots.values()) {
            if (!dot.seen) {
                dot.leaving = true;
                dot.targetX = -DOT * 2;
                dot.targetY = dot.y;
            }
        }
        redraw = true;
    }

    private Color chooseColor(VisitorDot visitor) {
        if (visitor.zone() == Zone.STAGE) {
            return Color.BLUE;
        }
        if (visitor.waiting()) {
            return Color.ORANGE;
        }
        return Color.GREEN;
    }

    private int zoneX(int zone) {
        return 5 + (zone % 2) * (BOX_W + 10);
    }

    private int zoneY(int zone) {
        return TOP + (zone / 2) * (BOX_H + 10);
    }

    private void setTarget(Dot dot, VisitorDot visitor, int place) {
        int zone = visitor.zone().ordinal();
        int x = zoneX(zone);
        int y = zoneY(zone);

        if (visitor.zone() == Zone.STAGE) {
            int row = Math.min(place / STAGE_PER_ROW, QUEUE_ROWS - 1);
            dot.targetX = x + 8 + (place % STAGE_PER_ROW) * STEP;
            dot.targetY = y + 38 + row * STEP;
        } else if (visitor.waiting()) {
            // the first in line is next to the serving box
            int row = Math.min(place / QUEUE_PER_ROW, QUEUE_ROWS - 1);
            int right = x + BOX_W - SERVER_W - 15;
            dot.targetX = right - (place % QUEUE_PER_ROW) * STEP;
            dot.targetY = y + 38 + row * STEP;
        } else {
            dot.targetX = x + BOX_W - SERVER_W + 2 + (place % 5) * STEP;
            dot.targetY = y + 38 + (place / 5) * STEP;
        }
    }

    private void moveDots() {
        for (Dot dot : dots.values()) {
            double dx = dot.targetX - dot.x;
            double dy = dot.targetY - dot.y;
            if (Math.abs(dx) > 0.5 || Math.abs(dy) > 0.5) {
                dot.x += dx * 0.2;
                dot.y += dy * 0.2;
                redraw = true;
            }
        }
        dots.values().removeIf(dot -> dot.leaving && dot.x < 0);
    }

    private void draw() {
        gc.setFill(Color.LIGHTGRAY);
        gc.fillRect(0, 0, getWidth(), getHeight());

        drawTexts();

        long now = System.nanoTime();
        Zone[] zones = Zone.values();
        for (int i = 0; i < zones.length; i++) {
            if (boxShown[i]) {
                gc.setGlobalAlpha(boxAlpha(i, now));
                drawBox(zones[i], BOX_NAMES[i]);
                gc.setGlobalAlpha(1.0);
            }
        }

        // the visitors come after all the boxes are there
        if (introDone()) {
            for (Dot dot : dots.values()) {
                gc.setFill(dot.color);
                gc.fillOval(dot.x, dot.y, DOT, DOT);
            }
        }
        drawFireworks(now);
    }

    private boolean introDone() {
        for (boolean shown : boxShown) {
            if (!shown) {
                return false;
            }
        }
        return true;
    }

    private double boxAlpha(int zone, long now) {
        double t = (now - shownAt[zone]) / 1e9 / FADE_SECONDS;
        return Math.max(0, Math.min(1, t));
    }

    private double boxCenterX(int zone) {
        return zoneX(zone) + BOX_W / 2.0;
    }

    private double boxCenterY(int zone) {
        return zoneY(zone) + BOX_H / 2.0;
    }

    // hides the boxes and sets a rocket for each of them, in random order
    private void startIntro() {
        long now = System.nanoTime();
        List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
        Collections.shuffle(order, random);
        for (int n = 0; n < order.size(); n++) {
            int zone = order.get(n);
            boxShown[zone] = false;
            launchAt[zone] = now + (long) ((0.2 + n * LAUNCH_GAP) * 1e9);
            launchX[zone] = Math.max(20, Math.min(getWidth() - 20, boxCenterX(zone) + (random.nextDouble() - 0.5) * 120));
        }
        redraw = true;
    }

    // moves the rockets, explodes them and moves the sparks
    private void updateFireworks(long now, double dt) {
        for (int i = 0; i < boxShown.length; i++) {
            if (!boxShown[i]) {
                if (now >= launchAt[i] && (now - launchAt[i]) / 1e9 >= ROCKET_SECONDS) {
                    explode(i, now);
                }
                redraw = true;
            } else if (boxAlpha(i, now) < 1.0) {
                redraw = true;
            }
        }

        if (!sparks.isEmpty()) {
            for (Spark spark : sparks) {
                spark.vy += GRAVITY * dt;
                spark.x += spark.vx * dt;
                spark.y += spark.vy * dt;
                spark.life -= dt / SPARK_SECONDS;
            }
            sparks.removeIf(spark -> spark.life <= 0);
            redraw = true;
        }
    }

    private void explode(int zone, long now) {
        boxShown[zone] = true;
        shownAt[zone] = now;

        double cx = boxCenterX(zone);
        double cy = boxCenterY(zone);
        Color color = FIREWORK_COLORS[random.nextInt(FIREWORK_COLORS.length)];
        Color color2 = FIREWORK_COLORS[random.nextInt(FIREWORK_COLORS.length)];
        for (int i = 0; i < SPARKS_PER_ROCKET; i++) {
            double angle = 2 * Math.PI * i / SPARKS_PER_ROCKET + random.nextDouble() * 0.2;
            double speed = 50 + random.nextDouble() * 110;
            Spark spark = new Spark();
            spark.x = cx;
            spark.y = cy;
            spark.vx = Math.cos(angle) * speed;
            spark.vy = Math.sin(angle) * speed;
            spark.color = i % 2 == 0 ? color : color2;
            sparks.add(spark);
        }
        redraw = true;
    }

    private void drawFireworks(long now) {
        double ground = getHeight();

        for (int i = 0; i < boxShown.length; i++) {
            if (boxShown[i] || now < launchAt[i]) {
                continue;
            }
            double t = Math.min(1.0, (now - launchAt[i]) / 1e9 / ROCKET_SECONDS);
            double tail = Math.max(0.0, t - 0.12);

            double x = rocketX(i, t);
            double y = rocketY(i, ground, t);

            gc.setStroke(Color.DARKORANGE);
            gc.setLineWidth(2);
            gc.strokeLine(rocketX(i, tail), rocketY(i, ground, tail), x, y);
            gc.setLineWidth(1);
            gc.setFill(Color.GOLD);
            gc.fillOval(x - 2.5, y - 2.5, 5, 5);
        }

        for (Spark spark : sparks) {
            gc.setGlobalAlpha(Math.max(0, spark.life));
            gc.setFill(spark.color);
            gc.fillOval(spark.x - 2, spark.y - 2, 4, 4);
        }
        gc.setGlobalAlpha(1.0);
    }

    private double rocketX(int zone, double t) {
        return launchX[zone] + (boxCenterX(zone) - launchX[zone]) * t;
    }

    private double rocketY(int zone, double ground, double t) {
        double ease = 1 - (1 - t) * (1 - t);   // fast at first, slows down near the top
        return ground + (boxCenterY(zone) - ground) * ease;
    }

    private void drawTexts() {
        gc.setFill(Color.BLACK);
        if (snapshot == null) {
            gc.fillText("Press Start simulation", 10, 20);
            return;
        }
        int present = snapshot.arrived() - snapshot.turnedAway() - snapshot.exited();
        gc.fillText("Time: " + (int) snapshot.time() + " min   Arrived: " + snapshot.arrived()
                + "   Turned away: " + snapshot.turnedAway() + "   Present: " + present
                + "   Left: " + snapshot.exited(), 10, 16);

        gc.setFill(Color.ORANGE);
        gc.fillOval(10, 27, DOT, DOT);
        gc.setFill(Color.GREEN);
        gc.fillOval(70, 27, DOT, DOT);
        gc.setFill(Color.BLUE);
        gc.fillOval(140, 27, DOT, DOT);
        gc.setFill(Color.BLACK);
        gc.fillText("queue", 20, 34);
        gc.fillText("served", 80, 34);
        gc.fillText("stage", 150, 34);
    }

    private int capacity(int zone) {
        if (snapshot == null) {
            return 0;
        }
        return snapshot.capacity()[zone];
    }

    private String gateText() {
        if (snapshot == null) {
            return "gate closed";
        }
        String text = snapshot.gateOpen() ? "gate open" : "gate closed";
        text += ", inside " + snapshot.inside();
        if (snapshot.festivalCapacity() > 0) {
            text += "/" + snapshot.festivalCapacity();
        }
        return text;
    }

    private String showText() {
        if (snapshot == null) {
            return "no show";
        }
        int minutes = (int) Math.ceil(snapshot.showMinutes());
        if (snapshot.showOn()) {
            return snapshot.showName() + " is on, ends in " + minutes + " min";
        }
        if (snapshot.showName().isEmpty()) {
            return "no more shows";
        }
        return "break, next: " + snapshot.showName() + " in " + minutes + " min";
    }

    private void drawBox(Zone zone, String name) {
        int number = zone.ordinal();
        int x = zoneX(number);
        int y = zoneY(number);

        gc.setFill(Color.WHITE);
        gc.fillRect(x, y, BOX_W, BOX_H);
        gc.setStroke(Color.BLACK);
        gc.strokeRect(x, y, BOX_W, BOX_H);

        gc.setFill(Color.BLACK);
        if (zone == Zone.STAGE) {
            gc.fillText(name + ": " + servingCount[number] + "/" + capacity(number) + " watching", x + 8, y + 16);
            gc.fillText(showText(), x + 8, y + 30);
        } else {
            gc.fillText(name + ": queue " + queueCount[number] + ", serving " + servingCount[number]
                    + "/" + capacity(number), x + 8, y + 16);
            if (zone == Zone.ENTRANCE) {
                gc.fillText(gateText(), x + 8, y + 30);
            }
            gc.setStroke(Color.GREEN);
            gc.strokeRect(x + BOX_W - SERVER_W, y + 34, SERVER_W - 5, BOX_H - 40);
        }
    }
}
