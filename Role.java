package com.example.mafia;

public class Role {
    private String name;
    private int color;
    private String description;
    private boolean isKiller;  // Can kill during night
    private boolean isProtector;  // Can protect during night
    private boolean isSilencer;  // Can silence during night
    private boolean isReporter;  // Can check if 2 players are on same team

    // Predefined roles
    public static final Role TOWN = new Role("TOWN", 0xFF4CAF50, "Regular townsperson", false, false, false, false);
    public static final Role MAFIA = new Role("MAFIA", 0xFFFF0000, "Can kill at night", true, false, false, false);
    public static final Role DOCTOR = new Role("DOCTOR", 0xFFFF9800, "Can protect at night", false, true, false, false);
    public static final Role LADY = new Role("LADY", 0xFFFF1493, "Mafia's ally. Can silence someone at night", false, false, true, false);
    public static final Role REPORTER = new Role("REPORTER", 0xFF00BFFF, "Can check if 2 players are on same team at night", false, false, false, true);

    public Role(String name, int color, String description, boolean isKiller, boolean isProtector, boolean isSilencer, boolean isReporter) {
        this.name = name;
        this.color = color;
        this.description = description;
        this.isKiller = isKiller;
        this.isProtector = isProtector;
        this.isSilencer = isSilencer;
        this.isReporter = isReporter;
    }

    // Simple constructor for custom roles
    public Role(String name) {
        this(name, 0xFF4CAF50, "Unknown role", false, false, false, false);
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

    public boolean isSilencer() {
        return isSilencer;
    }

    public boolean isReporter() {
        return isReporter;
    }

    public boolean isRedTeam() {
        return isKiller() || isSilencer();
    }

    // Get role from string
    public static Role fromString(String roleStr) {
        if (roleStr == null) return TOWN;
        switch (roleStr.toUpperCase()) {
            case "MAFIA":
                return MAFIA;
            case "DOCTOR":
                return DOCTOR;
            case "LADY":
                return LADY;
            case "REPORTER":
                return REPORTER;
            default:
                return TOWN;
        }
    }

    @Override
    public String toString() {
        return name;
    }
}
