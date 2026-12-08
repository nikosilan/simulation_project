package controller;

import javafx.application.Platform;
import simu.framework.IEngine;
import simu.model.MyEngine;
import view.ISimulatorUI;
import simu.model.FestivalConfig;
import simu.model.SimulationSnapshot;
import simu.model.SimulationResults;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public class Controller implements IControllerVtoM, IControllerMtoV {
	private static final long MAX_DELAY_MILLIS = 5000;

	private IEngine engine;
	private ISimulatorUI ui;

	private final AtomicReference<SimulationSnapshot> latestSnapshot = new AtomicReference<>();
	private final AtomicBoolean updatePending = new AtomicBoolean(false);
	
	public Controller(ISimulatorUI ui) {
		this.ui = ui;
	}

	/* Engine control: */
	@Override
	public boolean startSimulation() {
		try {
			FestivalConfig config = FestivalConfig.load();
			
			double duration = ui.getTime();
			int expectedVisitors = ui.getExpectedVisitors();
			long delay = ui.getDelay();

			if (!Double.isFinite(duration) || duration <= 0) {
				throw new IllegalArgumentException("Simulation time must be a positive number.");
			}
			if (expectedVisitors < 0) {
				throw new IllegalArgumentException("Expected visitors cannot be negative.");
			}
			if (delay < 0 || delay > MAX_DELAY_MILLIS) {
				throw new IllegalArgumentException("Delay must be between 0 and 5000 milliseconds.");
			}

			int entranceServers;
			int barServers;
			int toiletServers;
			try {
				entranceServers = ui.getEntranceServers();
				barServers = ui.getBarServers();
				toiletServers = ui.getToiletServers();
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Server counts must be valid integers.");
			}
			if (entranceServers <= 0) { 
				throw new IllegalArgumentException("Entrance servers must be a positive integer.");
			}
			if (barServers <= 0) {
				throw new IllegalArgumentException("Bar servers must be a positive integer.");
			}
			if (toiletServers <= 0) {
				throw new IllegalArgumentException("Toilet servers must be a positive integer.");
			}

			engine = new MyEngine(this, config, duration, expectedVisitors, entranceServers, barServers, toiletServers);

			engine.setSimulationTime(duration);
			engine.setDelay(delay);
			ui.getVisualisation().clearDisplay();
			((Thread) engine).start();
			return true;
		} catch (IOException | IllegalArgumentException e) {
			ui.showError(e.getMessage());
			return false;
		}
	}
	
	@Override
	public void stopSimulation() {
		if (engine != null) {
			engine.stopSimulation();
		}
	}

	@Override
	public void decreaseSpeed() {
		adjustDelay(1.10);
	}

	@Override
	public void increaseSpeed() {
		adjustDelay(0.90);
	}

	private void adjustDelay(double factor) {
		if (engine == null) {
			return;
		}
		long adjustedDelay = Math.round(engine.getDelay() * factor);
		engine.setDelay(Math.max(0, Math.min(MAX_DELAY_MILLIS, adjustedDelay)));
	}

	// The engine runs in its own thread, so UI updates have to go through Platform.runLater
	@Override
	public void showEndTime(double time) {
		Platform.runLater(()->ui.setEndingTime(time));
	}

	@Override
	public void showResults(SimulationResults results) {
		Platform.runLater(() -> ui.showResults(results));
	}

	@Override
	public void updateView(SimulationSnapshot snapshot) {
		latestSnapshot.set(snapshot);
		if (updatePending.compareAndSet(false, true)) {
			Platform.runLater(() -> {
				updatePending.set(false);
				SimulationSnapshot newest = latestSnapshot.get();
				if (newest != null) {
					ui.showSnapshot(newest);
				}
			});
		}
	}

	@Override
	public void visualiseCustomer() {
		Platform.runLater(() -> ui.getVisualisation().newCustomer());
	}
}
