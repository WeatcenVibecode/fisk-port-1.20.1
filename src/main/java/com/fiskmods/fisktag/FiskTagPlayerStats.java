package com.fiskmods.fisktag;

import java.util.UUID;

/**
 * Per-player runtime state and score metrics during a FiskTag match.
 */
public final class FiskTagPlayerStats {
    public static final float DEFAULT_MAX_HEALTH = 4.0f;

    private final UUID playerId;
    private final String playerName;
    private FiskTagTeam team;
    private float health = DEFAULT_MAX_HEALTH;
    private float maxHealth = DEFAULT_MAX_HEALTH;
    private float shieldHealth = 0.0f;
    private float maxArmor = 0.0f;
    private int kills = 0;
    private int deaths = 0;
    private int points = 0;
    private int streak = 0;
    private int captures = 0;
    private boolean alive = true;
    private int respawnTicks = 0;
    private String selectedWeaponId = "rifle";

    public FiskTagPlayerStats(UUID playerId, String playerName, FiskTagTeam team) {
        this.playerId = playerId;
        this.playerName = playerName;
        this.team = team;
    }

    public UUID getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public FiskTagTeam getTeam() { return team; }
    public void setTeam(FiskTagTeam team) { this.team = team; }

    public float getHealth() { return health; }
    public float getMaxHealth() { return maxHealth; }
    public float getShieldHealth() { return shieldHealth; }
    public void setShieldHealth(float shieldHealth) { this.shieldHealth = Math.max(0.0f, shieldHealth); }

    public int getKills() { return kills; }
    public int getDeaths() { return deaths; }
    public int getPoints() { return points; }
    public int getStreak() { return streak; }
    public int getCaptures() { return captures; }
    public boolean isAlive() { return alive; }
    public int getRespawnTicks() { return respawnTicks; }
    public String getSelectedWeaponId() { return selectedWeaponId; }
    public void setSelectedWeaponId(String selectedWeaponId) { this.selectedWeaponId = selectedWeaponId; }

    /** Original {@code FTPlayerData.updateHealthAndArmor}: the worn class sets the limits, full stays full. */
    public void updateClassStats(float health, float armor) {
        float prevMaxHealth = maxHealth;
        float prevMaxArmor = maxArmor;
        maxHealth = Math.max(1.0f, health);
        maxArmor = Math.max(0.0f, armor);
        if (!alive) {
            return;
        }
        if (this.health > maxHealth || prevMaxHealth < maxHealth && this.health >= prevMaxHealth) {
            this.health = maxHealth;
        }
        if (shieldHealth > maxArmor || prevMaxArmor < maxArmor && shieldHealth >= prevMaxArmor) {
            shieldHealth = maxArmor;
        }
    }

    public void addPoints(int delta) {
        this.points = Math.max(0, this.points + delta);
    }

    public void addKill(int bonusPoints) {
        this.kills++;
        this.streak++;
        this.points += 100 + bonusPoints;
    }

    public void addCapture() {
        this.captures++;
        this.points += 150;
    }

    public boolean applyDamage(float damage) {
        if (!alive || damage <= 0.0f) {
            return false;
        }
        float remaining = damage;
        if (shieldHealth > 0.0f) {
            float absorbed = Math.min(shieldHealth, remaining);
            shieldHealth -= absorbed;
            remaining -= absorbed;
        }
        health = Math.max(0.0f, health - remaining);
        return health <= 0.0f;
    }

    public void eliminate(int respawnDelayTicks) {
        this.alive = false;
        this.deaths++;
        this.streak = 0;
        this.health = 0.0f;
        this.shieldHealth = 0.0f;
        this.respawnTicks = Math.max(0, respawnDelayTicks);
    }

    public boolean tickRespawn() {
        if (alive || respawnTicks <= 0) {
            return false;
        }
        respawnTicks--;
        if (respawnTicks == 0) {
            respawn();
            return true;
        }
        return false;
    }

    public void respawn() {
        this.alive = true;
        this.health = maxHealth;
        this.shieldHealth = maxArmor;
        this.respawnTicks = 0;
    }

    public void resetForNewMatch(float maxHealth) {
        this.maxHealth = Math.max(1.0f, maxHealth);
        this.health = this.maxHealth;
        this.shieldHealth = maxArmor;
        this.kills = 0;
        this.deaths = 0;
        this.points = 0;
        this.streak = 0;
        this.captures = 0;
        this.alive = true;
        this.respawnTicks = 0;
    }
}
