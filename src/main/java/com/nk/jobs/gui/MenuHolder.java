package com.nk.jobs.gui;

import com.nk.jobs.JobType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class MenuHolder implements InventoryHolder {

    public enum Type { MAIN, ALL_JOBS, ACTIVE_JOBS, STATS, JOB_INFO, CONFIRM }

    private final Type type;
    private final JobType job;
    private final boolean joining;
    private Inventory inventory;

    public MenuHolder(Type type, JobType job, boolean joining) {
        this.type = type;
        this.job = job;
        this.joining = joining;
    }

    public Type type() { return type; }
    public JobType job() { return job; }
    public boolean joining() { return joining; }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
