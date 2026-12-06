package simu.model;

import simu.framework.Event;

public final class RestockEvent extends Event {
    private final BarProduct product;

    public RestockEvent(EventType type, double time, BarProduct product) {
        super(type, time);
        this.product = product;
    }

    public BarProduct getProduct() {
        return product;
    }
}
