package com.nk.jobs.quest;

import com.nk.jobs.JobType;

import java.util.Set;

public record QuestDef(String id, JobType job, String type, String name,
                       Set<String> targets, int amount, double money, double xp) {

    public boolean matches(String key) {
        return targets.isEmpty() || targets.contains("*") || targets.contains(key.toUpperCase());
    }
}
