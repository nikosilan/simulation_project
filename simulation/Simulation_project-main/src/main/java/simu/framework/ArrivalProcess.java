package simu.framework;
import eduni.distributions.*;
import simu.model.EventType;

public class ArrivalProcess {
	private ContinuousGenerator generator;
	private EventList eventList;
	private EventType type;

	public ArrivalProcess(ContinuousGenerator g, EventList tl, EventType type) {
		this.generator = g;
		this.eventList = tl;
		this.type = type;
	}

	// The next arrival comes after the given time (used for the first arrival when the gate opens later)
	public void generateNext(double from) {
		eventList.add(new Event(type, from + generator.sample()));
	}

	public void generateNext() {
		Event t = new Event(type, Clock.getInstance().getTime() + generator.sample());
		eventList.add(t);
	}

}
