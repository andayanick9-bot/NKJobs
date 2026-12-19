package com.nk.jobs.quest;

public class QuestProgress {
    public final String questId;
    public int progress;
    public boolean completed;
    public boolean claimed;
    public long expires; // 0 = hindi nag-e-expire

    public QuestProgress(String questId, long expires) {
        this.questId = questId;
        this.expires = expires;
    }
}
