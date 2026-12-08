package view;

import java.text.DecimalFormat;
import controller.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.stage.Stage;
import simu.framework.Trace;
import simu.framework.Trace.Level;
import javafx.scene.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.text.*;

import java.io.IOException;
import simu.model.FestivalConfig;

public class SimulatorGUI extends Application implements ISimulatorUI {
	private static final String DECIMAL_INPUT = "\\d*(\\.\\d*)?";
	private static final String INTEGER_INPUT = "\\d*";

	private IControllerVtoM controller;

	private TextField time;
	private TextField delay;
	private TextField expectedVisitors;
	private TextField entranceServers;
	private TextField barServers;
	private TextField toiletServers;

	private BarPanel barPanel;

	private Label results;
	private Label timeLabel;
	private Label delayLabel;
	private Label resultLabel;
	private Label expectedVisitorsLabel;
	private Label entranceServersLabel;
	private Label barServersLabel;
	private Label toiletServersLabel;
	
	private Button startButton;
	private Button stopButton;
	private Button slowButton;
	private Button speedUpButton;

	private IVisualisation display;


	@Override
	public void init() {
		Trace.setTraceLevel(Level.INFO);
		controller = new Controller(this);
	}

	@Override
	public void start(Stage primaryStage) {
		int entranceServerDefault;
		int barServerDefault;
		int toiletServerDefault;
		try {
			FestivalConfig config = FestivalConfig.load();
			entranceServerDefault = config.getPositiveInt("service.entrance.servers");
			barServerDefault = config.getPositiveInt("service.bar.servers");
			toiletServerDefault = config.getPositiveInt("service.toilet.servers");
		} catch (IOException | IllegalArgumentException e) {
			showError(e.getMessage());
			return;
		}
		
		try {
			primaryStage.setOnCloseRequest(t -> {
                Platform.exit();
                System.exit(0);
            });

			primaryStage.setTitle("Simulator");

			startButton = new Button();
			startButton.setText("Start simulation");
			startButton.setOnAction(event -> {
                if (controller.startSimulation()) {
                    startButton.setDisable(true);
                    stopButton.setDisable(false);
                }
            });

			stopButton = new Button();
			stopButton.setText("Stop simulation");
			stopButton.setDisable(true);
			stopButton.setOnAction(event -> {
				stopButton.setDisable(true);
				controller.stopSimulation();
			});

			slowButton = new Button();
			slowButton.setText("Slow down");
			slowButton.setOnAction(e -> controller.decreaseSpeed());

			speedUpButton = new Button();
			speedUpButton.setText("Speed up");
			speedUpButton.setOnAction(e -> controller.increaseSpeed());

			timeLabel = new Label("Simulation time in minutes:");
			timeLabel.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        time = new TextField("1440");
	        time.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        time.setPrefWidth(150);
	        time.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(DECIMAL_INPUT) ? change : null));

	        delayLabel = new Label("Delay:");
	        delayLabel.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        delay = new TextField("7");
	        delay.setPromptText("0–5000 ms");
	        delay.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        delay.setPrefWidth(150);
	        delay.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(INTEGER_INPUT) ? change : null));

	        expectedVisitorsLabel = new Label("Expected visitors:");
	        expectedVisitorsLabel.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        expectedVisitors = new TextField("500");
	        expectedVisitors.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        expectedVisitors.setPrefWidth(150);
	        expectedVisitors.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(INTEGER_INPUT) ? change : null));
	                	    
			entranceServersLabel = new Label("Entrance servers:");
			entranceServers = new TextField(Integer.toString(entranceServerDefault));
			entranceServers.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(INTEGER_INPUT) ? change : null));

			barServersLabel = new Label("Bar servers:");
			barServers = new TextField(Integer.toString(barServerDefault));
			barServers.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(INTEGER_INPUT) ? change : null));
				
			toiletServersLabel = new Label("Toilet servers:");
			toiletServers = new TextField(Integer.toString(toiletServerDefault));
			toiletServers.setTextFormatter(new TextFormatter<String>(change ->
				change.getControlNewText().matches(INTEGER_INPUT) ? change : null));

	        resultLabel = new Label("Total time:");
			resultLabel.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        results = new Label();
	        results.setFont(Font.font("Tahoma", FontWeight.NORMAL, 20));
	        results.setPrefWidth(150);

	        HBox hBox = new HBox();
	        hBox.setPadding(new Insets(15, 12, 15, 12)); // margins up, right, bottom, left
	        hBox.setSpacing(10);   // node distance 10 pixel
	        
	        GridPane grid = new GridPane();
	        grid.setAlignment(Pos.CENTER);
	        grid.setVgap(10);
	        grid.setHgap(5);

	        grid.add(timeLabel, 0, 0);   // column, row
	        grid.add(time, 1, 0);

			grid.add(expectedVisitorsLabel, 0, 1);
			grid.add(expectedVisitors, 1, 1);

	        grid.add(delayLabel, 0, 2);
	        grid.add(delay, 1, 2);

	        grid.add(entranceServersLabel, 0, 3);
	        grid.add(entranceServers, 1, 3);

	        grid.add(barServersLabel, 0, 4);
	        grid.add(barServers, 1, 4);

	        grid.add(toiletServersLabel, 0, 5);
	        grid.add(toiletServers, 1, 5);

	        grid.add(resultLabel, 0, 6);
	        grid.add(results, 1, 6);

	        grid.add(startButton,0, 7);
	        grid.add(stopButton, 1, 7);
	        grid.add(speedUpButton, 0, 8);
	        grid.add(slowButton, 1, 8);
	        
	        display = new FestivalVisualisation(600, 424);

	        barPanel = new BarPanel(600, 270);

	        VBox rightSide = new VBox(10, (Canvas) display, barPanel);

	        hBox.getChildren().addAll(grid, rightSide);
	        
	        Scene scene = new Scene(hBox);
	        primaryStage.setScene(scene);
	        primaryStage.show();
		} catch(Exception e) {
			e.printStackTrace();
		}
	}

	/* UI interface methods (controller calls) */
	@Override
	public double getTime(){
		try {
			return Double.parseDouble(time.getText().trim());
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Enter a valid simulation duration.");
		}
	}

	@Override
	public long getDelay(){
		try {
			return Long.parseLong(delay.getText().trim());
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Enter a delay between 0 and 5000 milliseconds.");
		}
	}

	@Override
	public void setEndingTime(double time) {
		 DecimalFormat formatter = new DecimalFormat("#0.00");
		 this.results.setText(formatter.format(time));
	}

	@Override
	public void showSnapshot(simu.model.SimulationSnapshot snapshot) {
		display.showSnapshot(snapshot);
		barPanel.showSnapshot(snapshot);
	}

	@Override
	public IVisualisation getVisualisation() {
		 return display;
	}

	@Override 
	public void showError(String message) { 
		Alert alert = new Alert(Alert.AlertType.ERROR);
		alert.setTitle("Config Error");
		alert.setHeaderText("Could not start simulation");
		alert.setContentText(message);
		alert.showAndWait();
	}

	@Override
	public void showResults(simu.model.SimulationResults results) {
		// the run is over, so a new one can be started
		startButton.setDisable(false);
		stopButton.setDisable(true);
		ResultsWindow.show(results);
	}

	@Override 
	public int getExpectedVisitors() {
		try {
			return Integer.parseInt(expectedVisitors.getText().trim());
		} catch (NumberFormatException exception) {
			throw new IllegalArgumentException("Enter a valid whole number of expected visitors.");
		}
	}

	@Override 
	public int getEntranceServers() {
		return Integer.parseInt(entranceServers.getText().trim());
	}

	@Override 
	public int getBarServers() {
		return Integer.parseInt(barServers.getText().trim());
	}

	@Override 
	public int getToiletServers() {
		return Integer.parseInt(toiletServers.getText().trim());
	}

	/* JavaFX-application (UI) start-up */
	public static void main(String[] args) {
		launch(args);
	}
}
