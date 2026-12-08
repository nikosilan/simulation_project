package view;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.*;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import simu.model.SimulationResults;
import simu.model.SimulationSnapshot.ProductInfo;

import java.util.Locale;

// The results window that opens when a run ends
public final class ResultsWindow {
	private static final String GREEN = "#2e7d32";
	private static final String ORANGE = "#ef6c00";
	private static final String BLUE = "#1565c0";
	private static final String RED = "#c62828";
	private static final String GREY = "#9e9e9e";
	private static final double TRACK_WIDTH = 220;

	private ResultsWindow() {
	}

	public static void show(SimulationResults r) {
		VBox content = new VBox(16);
		content.setPadding(new Insets(0, 0, 16, 0));
		content.setStyle("-fx-background-color: #f4f5f7;");

		content.getChildren().add(header(r));

		VBox body = new VBox(16);
		body.setPadding(new Insets(0, 20, 0, 20));
		body.getChildren().addAll(
				statCards(r),
				section("Waiting at service points", servicePoints(r)),
				section("Bar", bar(r)),
				section("Stage", stage(r)));
		content.getChildren().add(body);

		Button close = new Button("Close");
		close.setStyle("-fx-background-color: " + BLUE + "; -fx-text-fill: white; -fx-font-size: 14px;"
				+ "-fx-background-radius: 6; -fx-padding: 6 24 6 24;");
		HBox footer = new HBox(close);
		footer.setAlignment(Pos.CENTER_RIGHT);
		footer.setPadding(new Insets(0, 20, 0, 20));
		content.getChildren().add(footer);

		ScrollPane scroll = new ScrollPane(content);
		scroll.setFitToWidth(true);
		scroll.setStyle("-fx-background: #f4f5f7; -fx-background-color: #f4f5f7;");

		javafx.stage.Stage window = new javafx.stage.Stage();
		window.setTitle("Simulation results");
		window.setScene(new Scene(scroll, 660, 720));
		close.setOnAction(e -> window.close());
		window.show();
	}

	private static Region header(SimulationResults r) {
		String color = r.stopped() ? ORANGE : GREEN;
		Label title = new Label(r.stopped() ? "Simulation stopped" : "Simulation finished");
		title.setFont(Font.font("Tahoma", FontWeight.BOLD, 24));
		title.setTextFill(javafx.scene.paint.Color.WHITE);

		int hours = (int) (r.time() / 60);
		int minutes = (int) Math.round(r.time() % 60);
		Label time = new Label(String.format(Locale.ROOT, "Simulated time: %.0f min (%d h %d min)", r.time(), hours, minutes));
		time.setTextFill(javafx.scene.paint.Color.WHITE);
		time.setFont(Font.font("Tahoma", 14));

		VBox box = new VBox(4, title, time);
		box.setPadding(new Insets(18, 20, 18, 20));
		box.setStyle("-fx-background-color: " + color + ";");
		return box;
	}

	private static Region statCards(SimulationResults r) {
		HBox row = new HBox(10,
				card("Arrived", r.arrived(), BLUE),
				card("Admitted", r.admitted(), GREEN),
				card("Turned away", r.turnedAway(), r.turnedAway() > 0 ? RED : GREY),
				card("Left", r.exited(), GREY));
		for (javafx.scene.Node n : row.getChildren()) {
			HBox.setHgrow(n, Priority.ALWAYS);
		}
		return row;
	}

	private static Region card(String label, int value, String color) {
		Label number = new Label(String.valueOf(value));
		number.setFont(Font.font("Tahoma", FontWeight.BOLD, 28));
		number.setStyle("-fx-text-fill: " + color + ";");
		Label text = new Label(label);
		text.setStyle("-fx-text-fill: #616161;");
		VBox box = new VBox(2, number, text);
		box.setAlignment(Pos.CENTER);
		box.setMaxWidth(Double.MAX_VALUE);
		box.setPadding(new Insets(12));
		box.setStyle(cardStyle());
		return box;
	}

	private static Region servicePoints(SimulationResults r) {
		double longest = 1;
		for (SimulationResults.ServiceStat s : r.services()) {
			longest = Math.max(longest, s.avgTime());
		}
		VBox rows = new VBox(10);
		for (SimulationResults.ServiceStat s : r.services()) {
			String detail = s.served() == 0 ? "no visitors served"
					: String.format(Locale.ROOT, "%d served, wait %.1f min", s.served(), s.avgWait());
			// whole bar = average time at the point, orange part = waiting
			rows.getChildren().add(row(s.name(), twoPartBar(s.avgTime() / longest, s.avgWait() / longest, BLUE, ORANGE), detail));
		}
		Label note = small("Whole bar = average time spent at the service point, orange part = waiting in the queue");
		rows.getChildren().add(note);
		return rows;
	}

	private static Region bar(SimulationResults r) {
		int biggest = 1;
		for (ProductInfo p : r.products()) {
			biggest = Math.max(biggest, p.demand());
		}
		VBox rows = new VBox(10);
		int unmet = 0;
		for (ProductInfo p : r.products()) {
			unmet += p.unmet();
			String detail = p.sold() + " / " + p.demand() + " sold";
			if (p.unmet() > 0) {
				detail += "  \u2022 ran out";
			}
			rows.getChildren().add(row(p.name(), twoPartBar((double) p.demand() / biggest, (double) p.sold() / biggest, GREY, GREEN),
					detail));
		}
		rows.getChildren().add(small("Grey = demand, green = sold"
				+ (unmet > 0 ? ". Some drinks ran out of stock." : ". Nothing ran out of stock.")));
		return rows;
	}

	private static Region stage(SimulationResults r) {
		VBox rows = new VBox(10);
		if (r.shows().isEmpty()) {
			rows.getChildren().add(small("No shows started during this run."));
			return rows;
		}
		int cap = Math.max(1, r.stageCapacity());
		for (SimulationResults.ShowStat s : r.shows()) {
			String detail = s.entered() + " / " + r.stageCapacity() + " watched";
			if (s.turnedAway() > 0) {
				detail += "  \u2022 " + s.turnedAway() + " turned away (full)";
			}
			if (!s.finished()) {
				detail += "  \u2022 still on";
			}
			String color = s.turnedAway() > 0 ? RED : BLUE;
			rows.getChildren().add(row(s.name(), twoPartBar(Math.min(1.0, (double) s.entered() / cap), 0, color, color), detail));
		}
		return rows;
	}

	private static Region row(String name, Region bar, String detail) {
		Label nameLabel = new Label(name);
		nameLabel.setMinWidth(80);
		nameLabel.setFont(Font.font("Tahoma", FontWeight.BOLD, 13));
		Label detailLabel = new Label(detail);
		detailLabel.setStyle("-fx-text-fill: #424242;");
		HBox box = new HBox(10, nameLabel, bar, detailLabel);
		box.setAlignment(Pos.CENTER_LEFT);
		return box;
	}

	// grey track with two bars on top of it, both values are 0..1 of the track width
	private static Region twoPartBar(double back, double front, String backColor, String frontColor) {
		Region track = new Region();
		track.setMinSize(TRACK_WIDTH, 14);
		track.setPrefSize(TRACK_WIDTH, 14);
		track.setMaxSize(TRACK_WIDTH, 14);
		track.setStyle("-fx-background-color: #e0e0e0; -fx-background-radius: 7;");

		Region backBar = new Region();
		backBar.setPrefSize(Math.max(0, Math.min(1, back)) * TRACK_WIDTH, 14);
		backBar.setMaxSize(backBar.getPrefWidth(), 14);
		backBar.setStyle("-fx-background-color: " + backColor + "; -fx-background-radius: 7;");

		Region frontBar = new Region();
		frontBar.setPrefSize(Math.max(0, Math.min(1, front)) * TRACK_WIDTH, 14);
		frontBar.setMaxSize(frontBar.getPrefWidth(), 14);
		frontBar.setStyle("-fx-background-color: " + frontColor + "; -fx-background-radius: 7;");

		StackPane stack = new StackPane(track, backBar, frontBar);
		stack.setAlignment(Pos.CENTER_LEFT);
		StackPane.setAlignment(backBar, Pos.CENTER_LEFT);
		StackPane.setAlignment(frontBar, Pos.CENTER_LEFT);
		stack.setMinWidth(TRACK_WIDTH);
		stack.setMaxWidth(TRACK_WIDTH);
		return stack;
	}

	private static Region section(String title, Region content) {
		Label label = new Label(title);
		label.setFont(Font.font("Tahoma", FontWeight.BOLD, 16));
		VBox box = new VBox(10, label, content);
		box.setPadding(new Insets(14));
		box.setStyle(cardStyle());
		return box;
	}

	private static Label small(String text) {
		Label label = new Label(text);
		label.setStyle("-fx-text-fill: #757575; -fx-font-size: 11px;");
		label.setWrapText(true);
		return label;
	}

	private static String cardStyle() {
		return "-fx-background-color: white; -fx-background-radius: 10;"
				+ "-fx-effect: dropshadow(gaussian, rgba(0,0,0,0.12), 6, 0, 0, 1);";
	}
}
