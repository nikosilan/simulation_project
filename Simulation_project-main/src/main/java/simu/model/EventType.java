package simu.model;

import simu.framework.IEventType;

public enum EventType implements IEventType {
	VISITOR_ARRIVAL,
	ENTRANCE_COMPLETE,
	BAR_COMPLETE,
	TOILET_COMPLETE,
	PERFORMANCE_START,
	PERFORMANCE_END,
	BAR_RESTOCK
}
