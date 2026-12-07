package com.medicare.config;

import java.time.ZoneId;

/**
 * Single place that defines the time zone used for all "current date/time" calculations
 * (booking rules, slot availability, audit timestamps). Defaults to the server's zone.
 */
public final class AppClock {

    public static final ZoneId ZONE = ZoneId.systemDefault();

    private AppClock() {
    }
}
