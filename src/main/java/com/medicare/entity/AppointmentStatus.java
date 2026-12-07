package com.medicare.entity;

public enum AppointmentStatus {
    BOOKED, CONFIRMED, COMPLETED, CANCELLED;

    /** COMPLETED and CANCELLED are terminal states - nothing can change after them. */
    public boolean isFinal() {
        return this == COMPLETED || this == CANCELLED;
    }
}
