package com.smartRoute.entity;

public enum vehicleType {
    EV, ELECTRIC, PETROL;

    // Keep older ELECTRIC rows readable without a data migration.
    public static boolean isElectric(vehicleType value) {
        return value == EV || value == ELECTRIC;
    }
}
