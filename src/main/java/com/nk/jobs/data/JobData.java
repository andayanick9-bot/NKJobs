package com.nk.jobs.data;

import java.util.HashMap;
import java.util.Map;

public class JobData {
    public int level = 1;
    public double xp = 0;
    public double earned = 0;
    public final Map<String, Long> stats = new HashMap<>();

    public void addStat(String key, long amount) {
        stats.merge(key, amount, Long::sum);
    }
}
