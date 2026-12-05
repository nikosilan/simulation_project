package simu.model;

import simu.framework.Event;

public final class ServiceCompletion extends Event {
    private final Customer customer;

    public ServiceCompletion(EventType type, double time, Customer customer) {
        super(type, time);
        this.customer = customer;
    }
    public Customer getCustomer() {
        return customer;
    }
    
}
