package view;

public interface ISimulatorUI {
	// The Controller needs input which is passed to the Engine
	public double getTime();
	public long getDelay();
	int getExpectedVisitors();
	int getEntranceServers();
	int getBarServers();
	int getToiletServers();
	
	// Controller gives Engine produced results to the UI
	public void setEndingTime(double time);
	void showSnapshot(simu.model.SimulationSnapshot snapshot);
	
	// Controller requires
	public IVisualisation getVisualisation();

	void showError(String message);

	// called when the run ends
	void showResults(simu.model.SimulationResults results);
}
