package com.example.mafia;

public class Role {
    private String name;
    private int color;
    private String description;
    private boolean isKiller;  // Can kill during night
    private boolean isProtector;  // Can protect during night

    // Predefined roles
    public static final Role TOWN = new Role("TOWN", 0xFF4CAF50, "Regular townsperson", false, false);
    public static final Role MAFIA = new Role("MAFIA", 0xFFFF0000, "Can kill at night", true, false);
    public static final Role DOCTOR = new Role("DOCTOR", 0xFFFF9800, "Can protect at night", false, true);

    public Role(String name, int color, String description, boolean isKiller, boolean isProtector) {
        this.name = name;
        this.color = color;
        this.description = description;
        this.isKiller = isKiller;
        this.isProtector = isProtector;
    }

    // Simple constructor for custom roles
    public Role(String name) {
        this(name, 0xFF4CAF50, "Unknown role", false, false);
    }

    public String getName() {
        return name;
    }

    public int getColor() {
        return color;
    }

    public String getDescription() {
        return description;
    }

    public boolean isKiller() {
        return isKiller;
    }

    public boolean isProtector() {
        return isProtector;
    }

    // Get role from string
    public static Role fromString(String roleStr) {
        if (roleStr == null) return TOWN;
        switch (roleStr.toUpperCase()) {
            case "MAFIA":
                return MAFIA;
            case "DOCTOR":
                return DOCTOR;
            default:
                return TOWN;
        }
    }

    @Override
    public String toString() {
        return name;
    }
}