package dev.sanjay.blockledger.model;

import java.time.Clock;
import java.time.Instant;

public final class Refresh {
    private final Clock clock;
    private Instant next = Instant.MIN;
    private Instant deadline;
    private Instant last;
    private int failures;

    public Refresh(Clock clock) { this.clock = clock; }

    public boolean pending() { return deadline != null; }
    public Instant last() { return last; }
    public boolean attempted() { return failures > 0 || pending() || last != null; }

    public boolean request() {
        var now = clock.instant();
        expire();
        if (pending() || now.isBefore(next)) return false;
        deadline = now.plusSeconds(10);
        next = now.plusSeconds(3);
        return true;
    }

    public void expire() {
        var now = clock.instant();
        if (pending() && !now.isBefore(deadline)) {
            deadline = null;
            failures = Math.min(failures + 1, 4);
            next = now.plusSeconds(5L << failures);
        }
    }

    public boolean stale(int seconds) {
        return last == null || !clock.instant().isBefore(last.plusSeconds(seconds));
    }

    public void received() {
        last = clock.instant();
        deadline = null;
        failures = 0;
        next = last.plusSeconds(3);
    }
}