import view.SimulatorGUI;

/** Application entry point for the JavaFX festival simulator. */
public final class Main {
	private Main() {
	}

	/** Starts the simulator and forwards any command-line arguments. */
	public static void main(String... args) {
		SimulatorGUI.main(args);
	}
}
