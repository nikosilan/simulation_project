package controller;

/* interface for the engine */
public interface IControllerMtoV {
		public void showEndTime(double time);
		public void visualiseCustomer();
		// called once when the run has ended, also after Stop
		default void showResults(simu.model.SimulationResults results) {}
		default void updateView(simu.model.SimulationSnapshot snapshot) {}
}
