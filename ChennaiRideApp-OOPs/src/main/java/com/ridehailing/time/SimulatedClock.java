package com.ridehailing.time;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Deterministic simulated clock so every run produces identical timestamps and output.
 */
public final class SimulatedClock {
    private LocalDateTime currentTime;

    public SimulatedClock(LocalDateTime initialTime) {
        this.currentTime = Objects.requireNonNull(initialTime, "Initial time cannot be null");
    }

    public LocalDateTime now() {
        return currentTime;
    }

    public void advanceMinutes(long minutes) {
        if (minutes < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards by " + minutes + " minutes");
        }
        this.currentTime = this.currentTime.plusMinutes(minutes);
    }

    public void advanceSeconds(long seconds) {
        if (seconds < 0) {
            throw new IllegalArgumentException("Cannot move simulated clock backwards by " + seconds + " seconds");
        }
        this.currentTime = this.currentTime.plusSeconds(seconds);
    }

    public void setTime(LocalDateTime newTime) {
        Objects.requireNonNull(newTime, "New time cannot be null");
        if (newTime.isBefore(this.currentTime)) {
            throw new IllegalArgumentException("Simulated clock cannot move backwards from " + currentTime + " to " + newTime);
        }
        this.currentTime = newTime;
    }
}
