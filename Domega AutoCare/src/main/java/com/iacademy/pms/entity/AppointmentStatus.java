package com.iacademy.pms.entity;

public enum AppointmentStatus {
    SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED;

    /** True while the appointment still occupies a mechanic's and a vehicle's time. */
    public boolean isOpen() { return this == SCHEDULED || this == IN_PROGRESS; }
}
