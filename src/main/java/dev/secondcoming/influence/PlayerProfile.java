package dev.secondcoming.influence;

public final class PlayerProfile {
    private final String playerId;
    private double exposure;
    private InfluenceStage stage;
    private long lastAnomalyAt;
    private long lastStageChangeAt;

    public PlayerProfile(String playerId) {
        this(playerId, 0.0, InfluenceStage.CONTACT, 0L, System.currentTimeMillis());
    }

    public PlayerProfile(String playerId, double exposure, InfluenceStage stage, long lastAnomalyAt, long lastStageChangeAt) {
        this.playerId = playerId;
        this.exposure = Math.max(0.0, exposure);
        this.stage = stage == null ? InfluenceStage.CONTACT : stage;
        this.lastAnomalyAt = Math.max(0L, lastAnomalyAt);
        this.lastStageChangeAt = Math.max(0L, lastStageChangeAt);
    }

    public String getPlayerId() {
        return playerId;
    }

    public double getExposure() {
        return exposure;
    }

    public void addExposure(double amount) {
        if (amount > 0.0 && Double.isFinite(amount)) {
            exposure += amount;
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
}
