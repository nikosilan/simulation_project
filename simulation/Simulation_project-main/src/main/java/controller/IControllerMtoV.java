package controller;

/* interface for the engine */
public interface IControllerMtoV {
		public void showEndTime(double time);
		public void visualiseCustomer();
		default void updateView(simu.model.SimulationSnapshot snapshot) {}
}
