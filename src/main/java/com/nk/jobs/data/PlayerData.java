package com.nk.jobs.data;

import com.nk.jobs.JobType;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class PlayerData {
    private final UUID uuid;
    private final Map<JobType, JobData> jobs = new EnumMap<>(JobType.class);
    private final Set<JobType> active = EnumSet.noneOf(JobType.class);
    private boolean dirty;

    public PlayerData(UUID uuid) {
        this.uuid = uuid;
    }

    public UUID uuid() { return uuid; }

    public JobData job(JobType type) {
        return jobs.computeIfAbsent(type, k -> new JobData());
    }

    public Map<JobType, JobData> allJobs() { return jobs; }
    public Set<JobType> active() { return active; }
    public boolean isActive(JobType type) { return active.contains(type); }
    public boolean isDirty() { return dirty; }
    public void setDirty(boolean dirty) { this.dirty = dirty; }
}
