package simu.framework;

/* Controller uses this interface */
public interface IEngine {
	public void setSimulationTime(double time);
	public void setDelay(long time);
	public long getDelay();
	public void stopSimulation();
	public boolean isStopped();
}
