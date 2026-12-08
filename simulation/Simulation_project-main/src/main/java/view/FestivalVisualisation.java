package view;

import java.util.HashMap;
import java.util.Map;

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
        snapshot = null;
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
        drawBox(Zone.ENTRANCE, "Entrance");
        drawBox(Zone.BAR, "Bar");
        drawBox(Zone.TOILET, "Toilet");
        drawBox(Zone.STAGE, "Stage");

        for (Dot dot : dots.values()) {
            gc.setFill(dot.color);
            gc.fillOval(dot.x, dot.y, DOT, DOT);
        }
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
