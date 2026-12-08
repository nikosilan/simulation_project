package view;

public interface IVisualisation {
	public void clearDisplay();
	public void newCustomer();
	default void showSnapshot(simu.model.SimulationSnapshot snapshot) {}
}

