package com.ridehailing.notification;

import com.ridehailing.model.user.User;
import com.ridehailing.time.SimulatedClock;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public class NotificationLog {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("HH:mm");

    public static final class Entry {
        private final LocalDateTime timestamp;
        private final String userId;
        private final String userName;
        private final String channel;
        private final RideEvent event;
        private final String message;

        public Entry(LocalDateTime timestamp, String userId, String userName, String channel, RideEvent event, String message) {
            this.timestamp = timestamp;
            this.userId = userId;
            this.userName = userName;
            this.channel = channel;
            this.event = event;
            this.message = message;
        }

        public LocalDateTime getTimestamp() {
            return timestamp;
        }

        public String getUserId() {
            return userId;
        }

        public String getChannel() {
            return channel;
        }

        public RideEvent getEvent() {
            return event;
        }

        public String getMessage() {
            return message;
        }

        @Override
        public String toString() {
            return String.format("[%s] [%s] %s (%s) -> %s: %s",
                    timestamp.format(TIME_FMT), channel, userName, userId, event, message);
        }
    }

    private final SimulatedClock clock;
    private final List<Entry> entries = new ArrayList<>();

    public NotificationLog(SimulatedClock clock) {
        this.clock = Objects.requireNonNull(clock, "Clock cannot be null");
    }

    public void record(User recipient, String channel, RideEvent event, String message) {
        entries.add(new Entry(clock.now(), recipient.getId(), recipient.getName(), channel, event, message));
    }

    public List<Entry> getAll() {
        return Collections.unmodifiableList(entries);
    }

    public List<Entry> forUser(User user) {
        List<Entry> result = new ArrayList<>();
        for (Entry e : entries) {
            if (e.getUserId().equals(user.getId())) {
                result.add(e);
            }
        }
        return Collections.unmodifiableList(result);
    }

    public String formatForUser(User user) {
        List<Entry> list = forUser(user);
        if (list.isEmpty()) {
            return "  (no notifications for " + user.getName() + ")";
        }
        StringBuilder sb = new StringBuilder();
        for (Entry e : list) {
            sb.append("  ").append(e).append(System.lineSeparator());
        }
        return sb.toString();
    }
}
