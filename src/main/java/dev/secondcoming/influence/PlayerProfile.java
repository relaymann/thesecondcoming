package dev.secondcoming.influence;

public final class PlayerProfile {
    private double exposure;
    private InfluenceStage stage;
    private long lastAnomalyAt;
    private long lastStageChangeAt;
    private long lastHostAttemptAt;

    public PlayerProfile() {
        this(0.0, InfluenceStage.UNTOUCHED, 0L, System.currentTimeMillis());
    }

    public PlayerProfile(double exposure, InfluenceStage stage, long lastAnomalyAt, long lastStageChangeAt) {
        this.exposure = Double.isFinite(exposure) ? Math.max(0.0, exposure) : 0.0;
        this.stage = stage == null ? InfluenceStage.UNTOUCHED : stage;
        this.lastAnomalyAt = Math.max(0L, lastAnomalyAt);
        this.lastStageChangeAt = Math.max(0L, lastStageChangeAt);
    }

    public double getExposure() {
        return exposure;
    }

    public void addExposure(double amount) {
        if (amount > 0.0 && Double.isFinite(amount)) {
            double updated = exposure + amount;
            exposure = Double.isFinite(updated) ? updated : Double.MAX_VALUE;
        }
    }

    public InfluenceStage getStage() {
        return stage;
    }

    public void setStage(InfluenceStage stage) {
        if (stage != null && stage.ordinal() > this.stage.ordinal()) {
            this.stage = stage;
            lastStageChangeAt = System.currentTimeMillis();
        }
    }

    public long getLastAnomalyAt() {
        return lastAnomalyAt;
    }

    public void markAnomaly() {
        lastAnomalyAt = System.currentTimeMillis();
    }

    public long getLastStageChangeAt() {
        return lastStageChangeAt;
    }

    public long getLastHostAttemptAt() {
        return lastHostAttemptAt;
    }

    public void markHostAttempt() {
        lastHostAttemptAt = System.currentTimeMillis();
    }

    public void setLastHostAttemptAt(long timestamp) {
        lastHostAttemptAt = Math.max(0L, timestamp);
    }
}
