package view;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import simu.model.SimulationSnapshot;
import simu.model.SimulationSnapshot.ProductInfo;

// Shows the bar's stock and demand
public class BarPanel extends Canvas {
    private static final int FIRST_ROW = 40;
    private static final int STOCK_BAR_X = 75;
    private static final int STOCK_BAR_W = 120;
    private static final int DEMAND_BAR_X = 370;
    private static final int DEMAND_BAR_W = 130;

    private GraphicsContext gc;
    private SimulationSnapshot snapshot;

    public BarPanel(int w, int h) {
        super(w, h);
        gc = getGraphicsContext2D();
        draw();
    }

    public void showSnapshot(SimulationSnapshot newSnapshot) {
        snapshot = newSnapshot;
        draw();
    }

    private void draw() {
        gc.setFill(Color.LIGHTGRAY);
        gc.fillRect(0, 0, getWidth(), getHeight());
        gc.setFill(Color.BLACK);
        gc.fillText("Bar stock and demand", 10, 16);

        if (snapshot == null) {
            return;
        }

        gc.fillText("stock", STOCK_BAR_X, 32);
        gc.fillText("demand (blue) / sold (green)", DEMAND_BAR_X, 32);

        int biggest = 1;
        for (ProductInfo product : snapshot.products()) {
            biggest = Math.max(biggest, Math.max(product.demand(), product.sold()));
        }

        int rowHeight = Math.min(40, 160 / snapshot.products().size());
        int y = FIRST_ROW;
        for (ProductInfo product : snapshot.products()) {
            drawProduct(product, y, biggest);
            y += rowHeight;
        }

        gc.setFill(Color.BLACK);
        y += 10;
        for (String line : snapshot.barSummary().split("\n")) {
            gc.fillText(line, 10, y);
            y += 14;
        }
    }

    private void drawProduct(ProductInfo product, int y, int biggest) {
        gc.setFill(Color.BLACK);
        gc.fillText(product.name(), 10, y + 12);

        // green = plenty, orange = low, red = out
        double scale = Math.max(1, Math.max(product.startStock(), product.stock()));
        double fraction = product.stock() / scale;
        gc.setFill(Color.WHITE);
        gc.fillRect(STOCK_BAR_X, y, STOCK_BAR_W, 14);
        if (product.stock() == 0) {
            gc.setFill(Color.RED);
        } else if (fraction < 0.25) {
            gc.setFill(Color.ORANGE);
        } else {
            gc.setFill(Color.GREEN);
        }
        gc.fillRect(STOCK_BAR_X, y, STOCK_BAR_W * fraction, 14);
        gc.setStroke(Color.BLACK);
        gc.strokeRect(STOCK_BAR_X, y, STOCK_BAR_W, 14);

        gc.setFill(Color.BLACK);
        if (product.stock() == 0) {
            gc.setFill(Color.RED);
            gc.fillText("OUT", STOCK_BAR_X + STOCK_BAR_W + 6, y + 12);
        } else {
            gc.fillText(product.stock() + " left", STOCK_BAR_X + STOCK_BAR_W + 6, y + 12);
        }
        if (product.orderPending()) {
            gc.setFill(Color.ORANGE);
            gc.fillText("order sent", STOCK_BAR_X + STOCK_BAR_W + 52, y + 12);
        }

        gc.setFill(Color.BLUE);
        gc.fillRect(DEMAND_BAR_X, y, DEMAND_BAR_W * product.demand() / biggest, 7);
        gc.setFill(Color.GREEN);
        gc.fillRect(DEMAND_BAR_X, y + 8, DEMAND_BAR_W * product.sold() / biggest, 7);
        gc.setFill(Color.BLACK);
        gc.fillText(product.demand() + " / " + product.sold(), DEMAND_BAR_X + DEMAND_BAR_W + 6, y + 12);

        String firstOut = "";
        if (product.firstStockout() >= 0) {
            firstOut = " (first at " + (int) product.firstStockout() + ")";
        }
        gc.setFill(Color.DARKGRAY);
        gc.fillText("wanted but out: " + product.unmet() + "   left without drink: " + product.lost()
                + "   took other drink: " + product.substituted() + "   out of stock: "
                + (int) product.outOfStockTime() + " min" + firstOut + "   deliveries: " + product.deliveries(),
                10, y + 28);
    }
}
