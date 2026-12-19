package com.nk.jobs;

public enum JobType {
    MINER, FARMER, LUMBERJACK, FISHERMAN, HUNTER, BUILDER, EXPLORER;

    public String key() {
        return name().toLowerCase();
    }

    public static JobType fromString(String s) {
        if (s == null) return null;
        for (JobType t : values()) {
            if (t.name().equalsIgnoreCase(s)) return t;
        }
        return null;
    }
}
