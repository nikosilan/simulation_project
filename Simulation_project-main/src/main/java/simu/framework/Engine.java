package simu.framework;

import controller.IControllerMtoV;
import simu.model.ServicePoint;

public abstract class Engine extends Thread implements IEngine {
	private double simulationTime = 0;	// time when the simulation will be stopped
	private long delay = 0;
	private volatile boolean stopRequested = false;	// set by the UI thread, read by the engine thread
	private Clock clock;				// in order to simplify the code (clock.getClock() instead Clock.getInstance().getClock())
	
	protected EventList eventList;
	protected ServicePoint[] servicePoints;
	protected IControllerMtoV controller;

	public Engine(IControllerMtoV controller) {
		this.controller = controller;
		clock = Clock.getInstance();
		eventList = new EventList();
		/* Service Points are created in simu.model-package's class who is inheriting the Engine class */
	}

	@Override
	public void setSimulationTime(double time) {
		simulationTime = time;
	}
	
	@Override
	public void setDelay(long time) {
		this.delay = time;
	}
	
	@Override
	public long getDelay() {
		return delay;
	}
	
	// Stops after the current step. results() still runs so the stopped run can be shown.
	@Override
	public void stopSimulation() {
		stopRequested = true;
	}

	@Override
	public boolean isStopped() {
		return stopRequested;
	}

	@Override
	public void run() {
		clock.reset();
		eventList.clear();
		initialization(); // creating, e.g., the first event

		while (!eventList.isEmpty() && !stopRequested) {
			Event nextEvent = eventList.peek();

			if (nextEvent.getTime() > simulationTime) {
				break;
			}

			delay();
			if (stopRequested) {	// stopped while waiting: do not run this event
				break;
			}
			clock.setTime(eventList.getNextTime());
			runBEvents();
			tryCEvents();
			afterStep();
		}
		if (!stopRequested) {
			clock.setTime(simulationTime);	// normal end; a stopped run keeps the time it reached
		}
		results();
	}
	
	private void runBEvents() {
		while (!eventList.isEmpty() && eventList.getNextTime() == clock.getTime()){
			runEvent(eventList.remove());
		}
	}

	private void tryCEvents() {    // define protected, if you want to overwrite
		boolean eventExecuted;
		do {
			eventExecuted = false;
			for (ServicePoint point: servicePoints){
				if (point.hasAvailableServer() && point.isOnQueue() && point.isStartAllowed()){
					point.beginService();
					eventExecuted = true;
				}
			}
			if (tryAdditionalCEvents()) {
				eventExecuted = true;
			}
		} while (eventExecuted);
	}

	private void delay() {
		Trace.out(Trace.Level.INFO, "Delay " + delay);
		try {
			sleep(delay);
		} catch (InterruptedException e) {
			e.printStackTrace();
		}
	}

	protected void afterStep() {
	}

	protected boolean tryAdditionalCEvents() { // define protected, if you want to overwrite
		return false;
	}

	protected abstract void initialization(); 	// Defined in simu.model-package's class who is inheriting the Engine class
	protected abstract void runEvent(Event t);	// Defined in simu.model-package's class who is inheriting the Engine class
	protected abstract void results(); 			// Defined in simu.model-package's class who is inheriting the Engine class
}