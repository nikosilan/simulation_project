package simu.model;

import eduni.distributions.ContinuousGenerator;
import simu.framework.Clock;
import simu.framework.EventList;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class ServicePoint {
	private LinkedList<Customer> queue = new LinkedList<Customer>();
	private final List<Customer> inService = new ArrayList<>();
	private ContinuousGenerator generator;
	private EventList eventList;
	private EventType eventTypeScheduled;
	private int serverCount;
	private BooleanSupplier startAllowed = () -> true;

	private int busyServers;
	private double totalResponseTime;
	private double totalQueueTime;
	private double busyTime;
	private int servedCount;
	private int arrivalCount;

	public ServicePoint(ContinuousGenerator generator, EventList eventList, EventType eventType){
		this(generator, eventList, eventType, 1);
	}

	public ServicePoint(ContinuousGenerator generator, EventList eventlist, EventType eventType, int serverCount){
		if (serverCount <= 0) {
			throw new IllegalArgumentException("Server count must be positive");
		}

		this.generator = generator;
		this.eventList = eventlist;
		this.eventTypeScheduled = eventType;
		this.serverCount = serverCount;
	}

	private double samplePositiveServiceTime() {
		for (int attempt = 0; attempt < 1000; attempt++) {
			double sample = generator.sample();
			if (sample > 0) {
				return sample;
			}
		}
		throw new IllegalStateException("Failed to generate a positive service time after 1000 attempts");
	}

	public void addQueue(Customer customer) {   // First customer at the queue is always on the service
		customer.setQueueJoinTime(Clock.getInstance().getTime());
		queue.add(customer);
		arrivalCount++;
	}

	public void beginService() {
		if (!hasAvailableServer()) {
			throw new IllegalStateException("No available servers to begin service");
		}
		if (queue.isEmpty()) {
			throw new IllegalStateException("Queue is empty, cannot begin service");
		}

		double startTime = Clock.getInstance().getTime();
		double serviceTime = samplePositiveServiceTime();
		Customer customer = queue.removeFirst();


		customer.setServiceStartTime(startTime);
		inService.add(customer);
		eventList.add(new ServiceCompletion(eventTypeScheduled, startTime + serviceTime, customer));
		busyServers++;
	}
	public void completeService(Customer customer) {
		if (busyServers <= 0) {
			throw new IllegalStateException("No busy servers to complete service");
		}

		inService.remove(customer);
		double now = Clock.getInstance().getTime();
		double queueJoinTime = customer.getQueueJoinTime();
		double serviceStartTime = customer.getServiceStartTime();

		totalResponseTime += now - queueJoinTime;
		totalQueueTime += serviceStartTime - queueJoinTime;
		busyTime += now - serviceStartTime;
		servedCount++;
		busyServers--;
	}

	// Service can only start when this says true (for example when the festival is full)
	public void setStartAllowed(BooleanSupplier startAllowed) {
		this.startAllowed = startAllowed;
	}
	public boolean isStartAllowed() {
		return startAllowed.getAsBoolean();
	}
	public int getQueueLength() {
		return queue.size();
	}
	public int getBusyServers() {
		return busyServers;
	}
	public boolean hasAvailableServer() {
		return busyServers < serverCount;
	}
	public boolean isOnQueue() {
		return !queue.isEmpty();
	}
	public List<Customer> getQueuedCustomers() {
		return new ArrayList<>(queue);
	}
	public List<Customer> getServingCustomers() {
		return new ArrayList<>(inService);
	}
	public int getServerCount() {
		return serverCount;
	}
	public int getServedCount() {
		return servedCount;
	}
	public int getArrivalCount() {
		return arrivalCount;
	}
	public double getTotalResponseTime() {
		return totalResponseTime;
	}
	public double getTotalQueueTime() {
		return totalQueueTime;
	}
	public double getBusyTime() {
		return busyTime;
	}
}
