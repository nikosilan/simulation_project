package simu.model;

import controller.IControllerMtoV;
import eduni.distributions.Negexp;
import eduni.distributions.Normal;
import simu.framework.ArrivalProcess;
import simu.framework.Clock;
import simu.framework.Engine;
import simu.framework.Event;
import simu.framework.Trace;
import java.util.Map;
import eduni.distributions.Uniform;
import java.util.List;
import java.util.ArrayList;

public class MyEngine extends Engine {

	private ArrivalProcess arrivalProcess;
	private final Uniform uniformGenerator = new Uniform(0.0, 1.0);
	private final int maxActivities;
	private final Map<RouteOrigin, Map<VisitorState, Integer>> routingWeights;
	private final Stage stage;
	private final BarInventory barInventory;
	private final Entrance entrance;
	private int exitedCount;

	private record StageRequest(Customer visitor, RouteOrigin origin) {}
	private final List<StageRequest> stageRequests = new ArrayList<>();

	public MyEngine(IControllerMtoV controller, FestivalConfig config, double duration, int expectedVisitors, int entranceServers, int barServers, int toiletServers){
		super(controller);
		maxActivities = config.getPositiveInt("visitor.maxActivities");
		stage = Stage.fromConfig(config, duration);

		routingWeights = Map.of(
			RouteOrigin.ENTRANCE, Map.of(
				VisitorState.BAR, config.getNonNegativeInt("routing.entrance.bar"),
				VisitorState.TOILET, config.getNonNegativeInt("routing.entrance.toilet"),
				VisitorState.EXITED, config.getNonNegativeInt("routing.entrance.exited"),
				VisitorState.STAGE, config.getNonNegativeInt("routing.entrance.stage")
			),
			RouteOrigin.BAR, Map.of(
				VisitorState.BAR, config.getNonNegativeInt("routing.bar.bar"),
				VisitorState.TOILET, config.getNonNegativeInt("routing.bar.toilet"),
				VisitorState.EXITED, config.getNonNegativeInt("routing.bar.exited"),
				VisitorState.STAGE, config.getNonNegativeInt("routing.bar.stage")
			),
			RouteOrigin.TOILET, Map.of(
				VisitorState.BAR, config.getNonNegativeInt("routing.toilet.bar"),
				VisitorState.TOILET, config.getNonNegativeInt("routing.toilet.toilet"),
				VisitorState.EXITED, config.getNonNegativeInt("routing.toilet.exited"),
				VisitorState.STAGE, config.getNonNegativeInt("routing.toilet.stage")
			),
			RouteOrigin.STAGE, Map.of(
				VisitorState.BAR, config.getNonNegativeInt("routing.stage.bar"),
				VisitorState.TOILET, config.getNonNegativeInt("routing.stage.toilet"),
				VisitorState.EXITED, config.getNonNegativeInt("routing.stage.exited"),
				VisitorState.STAGE, config.getNonNegativeInt("routing.stage.stage")
			)
		);
		validateRoutingWeights();
		barInventory = BarInventory.fromConfig(config, uniformGenerator::sample);
		entrance = Entrance.fromConfig(config);

		long arrivalSeed = config.getLong("arrival.seed");

		if (expectedVisitors > 0) {
			double meanInterarrival = duration / expectedVisitors;
			arrivalProcess = new ArrivalProcess(new Negexp(meanInterarrival, arrivalSeed), eventList, EventType.VISITOR_ARRIVAL);
		}
		servicePoints = new ServicePoint[3];
	
		servicePoints[0]=new ServicePoint(new Normal(config.getPositiveDouble("service.entrance.mean"), config.getPositiveDouble("service.entrance.variance")), eventList, EventType.ENTRANCE_COMPLETE, entranceServers);
		servicePoints[0].setStartAllowed(() -> entrance.hasRoom(insideFestival()));
		servicePoints[1]=new ServicePoint(new Normal(config.getPositiveDouble("service.bar.mean"), config.getPositiveDouble("service.bar.variance")), eventList, EventType.BAR_COMPLETE, barServers);
		servicePoints[2]=new ServicePoint(new Normal(config.getPositiveDouble("service.toilet.mean"), config.getPositiveDouble("service.toilet.variance")), eventList, EventType.TOILET_COMPLETE, toiletServers);
	}

	// The first arrival comes after the gate has opened
	private void scheduleFirstArrival() {
		if (arrivalProcess != null) {
			arrivalProcess.generateNext(entrance.getOpens());
		}
	}

	// Visitors inside the festival: being served at the entrance or admitted, and not yet gone
	private int insideFestival() {
		return servicePoints[0].getBusyServers() + entrance.getAdmitted() - exitedCount;
	}

	// A visitor comes to the gate: joins the queue or is turned away
	private void arrive() {
		if (entrance.arrive(Clock.getInstance().getTime(), servicePoints[0].getQueueLength())) {
			servicePoints[0].addQueue(new Customer());
			controller.visualiseCustomer();
		} else {
			Trace.out(Trace.Level.INFO, "A visitor was turned away at the gate at " + Clock.getInstance().getTime());
		}
	}

	private void scheduleNextArrival() {
		if (arrivalProcess != null) {
			arrivalProcess.generateNext();
		}
	}
	// the stage is only an option while a show is on
	private void routeVisitor(Customer visitor, RouteOrigin origin) {
		routeVisitor(visitor, origin, stage.isPerformanceActive());
	}
	// allowStage is false when rerouting a visitor that the stage just turned away
	private void routeVisitor(Customer visitor, RouteOrigin origin, boolean allowStage) {
		visitor.setState(VisitorState.DECISION);
		
		if (visitor.getCompletedActivities() >= maxActivities) {
			finishVisit(visitor);
			return;
		}
		VisitorState destination = chooseDestination(origin, allowStage);
		if (destination == VisitorState.STAGE) {
			stageRequests.add(new StageRequest(visitor, origin));
			return;
		}

		visitor.setState(destination);

		switch (destination) {
			case BAR:
				visitor.setWantedProduct(barInventory.chooseProduct());
				servicePoints[1].addQueue(visitor);
				break;
			case TOILET:
				servicePoints[2].addQueue(visitor);
				break;
			case EXITED:
				finishVisit(visitor);
				break;
			default:
				throw new IllegalArgumentException("Invalid destination: " + destination);
		}
	}
	private void finishVisit(Customer visitor) {
		visitor.setState(VisitorState.EXITED);
		visitor.setRemovalTime(Clock.getInstance().getTime());
		exitedCount++;
		visitor.reportResults();
	}

	// weighted random choice, the stage weight is left out if allowStage is false
	private VisitorState chooseDestination(RouteOrigin origin, boolean allowStage) {
		Map<VisitorState, Integer> weights = routingWeights.get(origin);

		if (weights == null || weights.isEmpty()) {
			throw new IllegalArgumentException("No routing weights defined for origin: " + origin);
		}
		long totalWeight = 0;
		for (Map.Entry<VisitorState, Integer> entry : weights.entrySet()) {
			if (!allowStage && entry.getKey() == VisitorState.STAGE) {
				continue;
			}
			int weight = entry.getValue();
			if (weight < 0) {
				throw new IllegalArgumentException("Negative weight found for origin: " + origin + ", destination: " + entry.getKey());
			}
			totalWeight += weight;
		}
		if (totalWeight <= 0) {
			throw new IllegalArgumentException("Total weight must be positive for origin: " + origin);
		}

		double ticket = uniformGenerator.sample() * totalWeight;
		VisitorState lastPositiveDestination = null;
		
		for (Map.Entry<VisitorState, Integer> entry : weights.entrySet()) {
			if (!allowStage && entry.getKey() == VisitorState.STAGE) {
				continue;
			}
			int weight = entry.getValue();
			if (weight == 0) {
				continue;
			}
			lastPositiveDestination = entry.getKey();
			ticket -= weight;
			if (ticket < 0) {
				return entry.getKey();
			}
		}

		if (lastPositiveDestination == null) {
			throw new IllegalStateException("No valid destination found for origin: " + origin);
		}
		return lastPositiveDestination;
	}
	private Customer finishService(ServicePoint servicePoint, Event event) {
		if (!(event instanceof ServiceCompletion completion)) {
			throw new IllegalStateException("Event is not a ServiceCompletion event.");
		}
		Customer customer = completion.getCustomer();
		servicePoint.completeService(customer);
		return customer;
	}
	// every origin needs a positive weight and at least one destination that is not the stage
	private void validateRoutingWeights() {
		for (Map.Entry<RouteOrigin, Map<VisitorState, Integer>> row : routingWeights.entrySet()) {
			long totalWeight = 0;
			long nonStageWeight = 0;

			for (Map.Entry<VisitorState, Integer> destination : row.getValue().entrySet()) {
				int weight = destination.getValue();
				totalWeight += weight;

				if (destination.getKey() != VisitorState.STAGE) {
					nonStageWeight += weight;
				}
			}
			if (totalWeight <= 0) {
				throw new IllegalArgumentException("Total routing weight for origin " + row.getKey() + " must be positive.");
			}
			if (nonStageWeight == 0) {
				throw new IllegalArgumentException("Routing weights for " + row.getKey() + " must include a positive nonstage destination");
			}
		}
	}
	
	private void sellDrink(Customer visitor) {
		BarProduct wanted = visitor.getWantedProduct();
		BarProduct sold = barInventory.serve(wanted, Clock.getInstance().getTime());

		if (sold == null) {
			Trace.out(Trace.Level.INFO, "Customer #" + visitor.getId() + " wanted " + wanted.getName() +
				" but it is out of stock, no sale");
			return;
		}
		if (sold != wanted) {
			Trace.out(Trace.Level.INFO, "Customer #" + visitor.getId() + " wanted " + wanted.getName() +
				" but took " + sold.getName() + " instead");
		}
		orderIfLow(sold);
	}

	private void orderIfLow(BarProduct product) {
		if (barInventory.needsOrder(product)) {
			barInventory.makeOrder(product);
			double arrival = Clock.getInstance().getTime() + barInventory.getDeliveryTime();
			eventList.add(new RestockEvent(EventType.BAR_RESTOCK, arrival, product));
			Trace.out(Trace.Level.INFO, "Bar ordered " + product.getName() + ", delivery at " + arrival);
		}
	}

	public BarInventory getBarInventory() {
		return barInventory;
	}

	public Entrance getEntrance() {
		return entrance;
	}

	public Stage getStage() {
		return stage;
	}

	private void publishSnapshot() {
		List<SimulationSnapshot.VisitorDot> dots = new ArrayList<>();
		addDots(dots, servicePoints[0], SimulationSnapshot.Zone.ENTRANCE);
		addDots(dots, servicePoints[1], SimulationSnapshot.Zone.BAR);
		addDots(dots, servicePoints[2], SimulationSnapshot.Zone.TOILET);
		for (Customer visitor : stage.getAttendees()) {
			dots.add(new SimulationSnapshot.VisitorDot(visitor.getId(), SimulationSnapshot.Zone.STAGE, false));
		}

		int[] capacity = {servicePoints[0].getServerCount(), servicePoints[1].getServerCount(),
				servicePoints[2].getServerCount(), stage.getCapacity()};
		double now = Clock.getInstance().getTime();

		String showName = "";
		double showMinutes = 0;
		Show current = stage.getCurrentShow();
		if (current != null) {
			showName = current.getName();
			showMinutes = current.getEnd() - now;
		} else if (stage.getNextShow(now) != null) {
			showName = stage.getNextShow(now).getName();
			showMinutes = stage.getNextShow(now).getStart() - now;
		}

		controller.updateView(new SimulationSnapshot(now, entrance.getArrived(), entrance.getTurnedAway(), exitedCount,
				dots, capacity, entrance.isOpen(now), insideFestival(), entrance.getFestivalCapacity(),
				stage.isPerformanceActive(), showName, showMinutes, barInventory.getInfo(now), barInventory.summary()));
	}

	private void addDots(List<SimulationSnapshot.VisitorDot> dots, ServicePoint point, SimulationSnapshot.Zone zone) {
		for (Customer visitor : point.getServingCustomers()) {
			dots.add(new SimulationSnapshot.VisitorDot(visitor.getId(), zone, false));
		}
		for (Customer visitor : point.getQueuedCustomers()) {
			dots.add(new SimulationSnapshot.VisitorDot(visitor.getId(), zone, true));
		}
	}

	@Override
	protected void afterStep() {
		entrance.updatePeaks(servicePoints[0].getQueueLength(), insideFestival());
		publishSnapshot();
	}

	@Override
	protected void initialization() {
		Customer.resetForNewRun();
		stage.reset();
		stageRequests.clear();
		entrance.reset();
		exitedCount = 0;

		for (BarProduct product : barInventory.getProducts()) {
			orderIfLow(product);
		}

		for (Show show : stage.getShows()) {
			eventList.add(new ShowEvent(EventType.PERFORMANCE_START, show.getStart(), show));
			eventList.add(new ShowEvent(EventType.PERFORMANCE_END, show.getEnd(), show));
		}
		scheduleFirstArrival();
		publishSnapshot();
	}

	@Override
	protected void runEvent(Event event) {  // B phase events

		switch ((EventType)event.getType()){
		case VISITOR_ARRIVAL:
			arrive();
			scheduleNextArrival();
			break;

		case ENTRANCE_COMPLETE:
			Customer admitted = finishService(servicePoints[0], event);
			entrance.admit();
			routeVisitor(admitted, RouteOrigin.ENTRANCE);
			break;

		case BAR_COMPLETE:
			Customer fromBar = finishService(servicePoints[1], event);
			sellDrink(fromBar);
			fromBar.recordCompletedActivity();
			routeVisitor(fromBar, RouteOrigin.BAR);
			break;

		case TOILET_COMPLETE:
			Customer fromToilet = 	finishService(servicePoints[2], event);
			fromToilet.recordCompletedActivity();
			routeVisitor(fromToilet, RouteOrigin.TOILET);
			break;
		
		case BAR_RESTOCK:
			BarProduct delivered = ((RestockEvent) event).getProduct();
			barInventory.deliver(delivered, Clock.getInstance().getTime());
			Trace.out(Trace.Level.INFO, "Bar got a delivery of " + delivered.getName() +
				" (stock: " + delivered.getStock() + ")");
			break;

		case PERFORMANCE_START:
			Show starting = ((ShowEvent) event).getShow();
			stage.startPerformance(starting);
			Trace.out(Trace.Level.INFO, "Show " + starting.getName() + " started at " + Clock.getInstance().getTime());
			break;

		case PERFORMANCE_END:
			Show ending = stage.getCurrentShow();
			List<Customer> departingVisitors = stage.endPerformance();
			for (Customer departingVisitor : departingVisitors) {
				departingVisitor.recordCompletedActivity();

				Trace.out(Trace.Level.INFO, "Customer #" + 
					departingVisitor.getId() + 
					" left the stage at " + Clock.getInstance().getTime() +
					" (attendance: " + departingVisitors.size() + "/" + stage.getCapacity() + ")");
					
				routeVisitor(departingVisitor, RouteOrigin.STAGE);
			}
			Trace.out(Trace.Level.INFO, "Show " + ending.getName() + " ended at " + Clock.getInstance().getTime());
			break;
		}	
	}

	@Override
	protected boolean tryAdditionalCEvents() {
		if (stageRequests.isEmpty()) {
			return false;
		}
		List <StageRequest> requests = new ArrayList<>(stageRequests);
		stageRequests.clear();
		for (StageRequest request : requests) {
			Customer visitor = request.visitor();

			if (stage.admit(visitor, Clock.getInstance().getTime())) {
				Trace.out(Trace.Level.INFO, "Customer #" + 
					visitor.getId() + 
					" entered the stage at " + Clock.getInstance().getTime() +
					" (attendance: " + stage.getAttendance() + "/" + stage.getCapacity() + ")");
			} else {
				Trace.out(Trace.Level.INFO, "Customer #" + 
					visitor.getId() +
					" could not enter the stage at " + Clock.getInstance().getTime() +
					"; rerouting");
				
				routeVisitor(visitor, request.origin(), false);
			}
		}
		return true;
}

	@Override
	protected void results() {
		double now = Clock.getInstance().getTime();
		controller.showEndTime(now);

		StringBuilder text = new StringBuilder();
		if (isStopped()) {
			text.append(String.format(java.util.Locale.ROOT, "Simulation stopped manually at %.1f min.\n\n", now));
		} else {
			text.append(String.format(java.util.Locale.ROOT, "Simulation finished at %.1f min.\n\n", now));
		}

		text.append("Service points\n");
		String[] names = {"Entrance", "Bar", "Toilet"};
		for (int i = 0; i < servicePoints.length; i++) {
			ServicePoint point = servicePoints[i];
			int served = point.getServedCount();
			String label = names[i];
			if (i == 1) { // only the bar shows its staff count
				label = "Bar (staff: " + point.getServerCount() + ")";
			}
			if (served == 0) {
				text.append(label + ": no visitors served\n");
			} else {
				double avgTime = point.getTotalResponseTime() / served; // R = W / C
				double avgWait = point.getTotalQueueTime() / served;
				text.append(String.format(java.util.Locale.ROOT,
						"%s: %d arrived, %d served, average time %.1f min (of which waiting %.1f min)%n",
						label, point.getArrivalCount(), served, avgTime, avgWait));
			}
		}
		text.append("\n");

		publishSnapshot();
		int atGate = servicePoints[0].getQueueLength() + servicePoints[0].getBusyServers();
		text.append(entrance.report(now, atGate)).append("\n");
		text.append(barInventory.report(now)).append("\n");
		text.append(stage.report(now));

		String resultText = text.toString();
		System.out.println(resultText);	// the console still gets the same report

		List<SimulationResults.ServiceStat> services = new ArrayList<>();
		for (int i = 0; i < servicePoints.length; i++) {
			ServicePoint point = servicePoints[i];
			int served = point.getServedCount();
			double avgTime = served == 0 ? 0 : point.getTotalResponseTime() / served;
			double avgWait = served == 0 ? 0 : point.getTotalQueueTime() / served;
			services.add(new SimulationResults.ServiceStat(names[i], point.getServerCount(), served, avgTime, avgWait));
		}

		List<SimulationResults.ShowStat> shows = new ArrayList<>();
		for (Show show : stage.getShows()) {
			if (show.getStart() > now) {
				continue;	// has not started, so nothing to report
			}
			shows.add(new SimulationResults.ShowStat(show.getName(), show.getEntered(), show.getTurnedAway(),
					show.getFullAt(), show.getEnd() <= now));
		}

		controller.showResults(new SimulationResults(now, isStopped(), entrance.getArrived(), entrance.getAdmitted(),
				entrance.getTurnedAway(), exitedCount, entrance.getPeakQueue(), entrance.getPeakInside(),
				services, barInventory.getInfo(now), stage.getCapacity(), shows, resultText));
	}
}
