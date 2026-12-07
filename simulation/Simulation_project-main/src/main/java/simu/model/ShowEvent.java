package simu.model;

import simu.framework.Event;

public final class ShowEvent extends Event {
    private final Show show;

    public ShowEvent(EventType type, double time, Show show) {
        super(type, time);
        this.show = show;
    }

    public Show getShow() {
        return show;
    }
}
