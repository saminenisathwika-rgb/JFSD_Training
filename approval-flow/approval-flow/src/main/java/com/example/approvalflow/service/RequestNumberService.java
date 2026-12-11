package com.example.approvalflow.service;

import com.example.approvalflow.repository.RequestRepository;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.time.ZoneOffset;

/**
 * Generates request numbers like REQ-2026-000014 WITHOUT a third collection
 * and WITHOUT count()+1.
 *
 * On first use (and each new year) it reads the highest issued number from the
 * requests collection, then hands out the next numbers from an in-memory counter
 * inside a synchronized method (safe for concurrent requests in one instance).
 * The unique index on requestNo is the safety net if several instances run;
 * RequestService retries after a DuplicateKeyException.
 */
@Service
public class RequestNumberService {

    private final RequestRepository requestRepository;
    private int currentYear = 0;
    private long counter = 0;

    public RequestNumberService(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    public synchronized String next() {
        int year = Year.now(ZoneOffset.UTC).getValue();
        if (year != currentYear) {
            currentYear = year;
            counter = loadHighest(year);
        }
        counter++;
        return String.format("REQ-%d-%06d", year, counter);
    }

    /** Forget the cached counter so the next call re-reads MongoDB. */
    public synchronized void reset() {
        currentYear = 0;
    }

    private long loadHighest(int year) {
        String prefix = "REQ-" + year + "-";
        return requestRepository.findFirstByRequestNoStartingWithOrderByRequestNoDesc(prefix)
                .map(r -> {
                    try {
                        return Long.parseLong(r.getRequestNo().substring(prefix.length()));
                    } catch (NumberFormatException e) {
                        return 0L;
                    }
                })
                .orElse(0L);
    }
}
