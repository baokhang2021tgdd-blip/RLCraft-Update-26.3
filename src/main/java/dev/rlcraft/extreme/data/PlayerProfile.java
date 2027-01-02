package dev.rlcraft.extreme.data;

import dev.rlcraft.extreme.core.util.Numbers;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Mutable in-memory state of one player. Accessed only on the main thread after being loaded into
 * {@link PlayerDataManager}; persistence receives an immutable {@link ProfileSnapshot}.
 */
public final class PlayerProfile {

    /** Active body condition entry stored with remaining duration in seconds and severity (1..3). */
    public static final class ConditionState {
        private int level;
        private int remainingSeconds;

        public ConditionState(int level, int remainingSeconds) {
            this.level = Math.max(1, level);
            this.remainingSeconds = Math.max(0, remainingSeconds);
        }

        public int level() {
            return level;
        }

        public void setLevel(int level) {
            this.level = Numbers.clamp(level, 1, 3);
        }

        public int remainingSeconds() {
            return remainingSeconds;
        }

        public void setRemainingSeconds(int remainingSeconds) {
            this.remainingSeconds = Math.max(0, remainingSeconds);
        }
    }

    private final UUID uuid;
    private String lastName;

    // Survival
    private double temperature = 50.0;
    private double thirst = 20.0;
    private double fatigue = 0.0;
    private int tempBuffTicks = 0;
    private double tempBuffAmount = 0.0;

    // Body conditions keyed by enum id (uppercase string so core does not depend on survival package)
    private final Map<String, ConditionState> conditions = new java.util.LinkedHashMap<>();

    // Progression XP keyed by skill id (ATTACK/COMBAT, MINING, GATHERING, DEFENSE, MAGIC, FARMING, BUILDING, AGILITY)
    private final Map<String, Double> skillXp = new java.util.LinkedHashMap<>();

    // First Aid 8-region body health keyed by part id (HEAD, BODY, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG, LEFT_FOOT, RIGHT_FOOT)
    private final Map<String, Double> bodyParts = new java.util.LinkedHashMap<>();

    // Preferences
    private boolean scoreboardEnabled = true;
    private boolean actionBarEnabled = true;

    // Runtime-only (not persisted)
    private transient double targetTemperature = 50.0;
    private transient String temperatureSummary = "";
    private transient boolean dirty;

    public PlayerProfile(UUID uuid, String lastName) {
        this.uuid = uuid;
        this.lastName = lastName == null ? "" : lastName;
    }

    public UUID uuid() {
        return uuid;
    }

    public String lastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        if (lastName != null && !lastName.equals(this.lastName)) {
            this.lastName = lastName;
            dirty = true;
        }
    }

    public double temperature() {
        return temperature;
    }

    public void setTemperature(double temperature) {
        double clamped = Numbers.clamp(temperature, 0.0, 100.0);
        if (Math.abs(clamped - this.temperature) > 0.05) {
            this.temperature = clamped;
            dirty = true;
        }
    }

    public double targetTemperature() {
        return targetTemperature;
    }

    public void setTargetTemperature(double targetTemperature) {
        this.targetTemperature = Numbers.clamp(targetTemperature, 0.0, 100.0);
    }

    public String temperatureSummary() {
        return temperatureSummary;
    }

    public void setTemperatureSummary(String temperatureSummary) {
        this.temperatureSummary = temperatureSummary == null ? "" : temperatureSummary;
    }

    public double thirst() {
        return thirst;
    }

    public void setThirst(double thirst) {
        double clamped = Numbers.clamp(thirst, 0.0, 20.0);
        if (Math.abs(clamped - this.thirst) > 0.02) {
            this.thirst = clamped;
            dirty = true;
        }
    }

    public double fatigue() {
        return fatigue;
    }

    public void setFatigue(double fatigue) {
        double clamped = Numbers.clamp(fatigue, 0.0, 100.0);
        if (Math.abs(clamped - this.fatigue) > 0.05) {
            this.fatigue = clamped;
            dirty = true;
        }
    }

    public int tempBuffTicks() {
        return tempBuffTicks;
    }

    public double tempBuffAmount() {
        return tempBuffAmount;
    }

    public void setTempBuff(double amount, int seconds) {
        this.tempBuffAmount = amount;
        this.tempBuffTicks = Math.max(0, seconds);
        this.dirty = true;
    }

    public void tickTempBuff(int seconds) {
        if (tempBuffTicks > 0) {
            tempBuffTicks = Math.max(0, tempBuffTicks - seconds);
            if (tempBuffTicks == 0) {
                tempBuffAmount = 0.0;
            }
            dirty = true;
        }
    }

    public Map<String, ConditionState> conditions() {
        return conditions;
    }

    public ConditionState condition(String id) {
        return conditions.get(id.toUpperCase(Locale.ROOT));
    }

    public void setCondition(String id, int level, int seconds) {
        String key = id.toUpperCase(Locale.ROOT);
        if (seconds <= 0) {
            if (conditions.remove(key) != null) {
                dirty = true;
            }
            return;
        }
        conditions.put(key, new ConditionState(level, seconds));
        dirty = true;
    }

    public boolean removeCondition(String id) {
        if (conditions.remove(id.toUpperCase(Locale.ROOT)) != null) {
            dirty = true;
            return true;
        }
        return false;
    }

    public Map<String, Double> skillXp() {
        return skillXp;
    }

    public double xp(String skillId) {
        String key = skillId.toUpperCase(Locale.ROOT);
        Double val = skillXp.get(key);
        if (val != null) {
            return val;
        }
        if ("COMBAT".equals(key)) {
            return skillXp.getOrDefault("ATTACK", 0.0);
        }
        if ("ATTACK".equals(key)) {
            return skillXp.getOrDefault("COMBAT", 0.0);
        }
        return 0.0;
    }

    public void setXp(String skillId, double xp) {
        skillXp.put(normalizeSkillKey(skillId), Math.max(0.0, xp));
        dirty = true;
    }

    public void addXp(String skillId, double amount) {
        if (amount <= 0) {
            return;
        }
        String key = normalizeSkillKey(skillId);
        skillXp.put(key, skillXp.getOrDefault(key, 0.0) + amount);
        dirty = true;
    }

    public int skillPoints(String skillId) {
        String key = "PTS_" + normalizeSkillKey(skillId);
        return (int) Math.round(Math.max(0.0, skillXp.getOrDefault(key, 0.0)));
    }

    public void setSkillPoints(String skillId, int points) {
        String key = "PTS_" + normalizeSkillKey(skillId);
        skillXp.put(key, (double) Math.max(0, points));
        dirty = true;
    }

    public void addSkillPoints(String skillId, int delta) {
        if (delta <= 0) {
            return;
        }
        setSkillPoints(skillId, skillPoints(skillId) + delta);
    }

    private static String normalizeSkillKey(String skillId) {
        String key = skillId.toUpperCase(Locale.ROOT);
        return "COMBAT".equals(key) ? "ATTACK" : key;
    }

    public Map<String, Double> bodyParts() {
        return bodyParts;
    }

    public double bodyPartHp(String partId, double defaultMax) {
        return bodyParts.getOrDefault(partId.toUpperCase(Locale.ROOT), defaultMax);
    }

    public void setBodyPartHp(String partId, double hp, double maxHp) {
        String key = partId.toUpperCase(Locale.ROOT);
        double clamped = Numbers.clamp(hp, 0.0, maxHp);
        Double prev = bodyParts.get(key);
        if (prev == null || Math.abs(prev - clamped) > 0.01) {
            bodyParts.put(key, clamped);
            dirty = true;
        }
    }

    public boolean scoreboardEnabled() {
        return scoreboardEnabled;
    }

    public void setScoreboardEnabled(boolean scoreboardEnabled) {
        if (this.scoreboardEnabled != scoreboardEnabled) {
            this.scoreboardEnabled = scoreboardEnabled;
            dirty = true;
        }
    }

    public boolean actionBarEnabled() {
        return actionBarEnabled;
    }

    public void setActionBarEnabled(boolean actionBarEnabled) {
        if (this.actionBarEnabled != actionBarEnabled) {
            this.actionBarEnabled = actionBarEnabled;
            dirty = true;
        }
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markClean() {
        dirty = false;
    }

    public void markDirty() {
        dirty = true;
    }

    /** Creates an immutable snapshot safe to hand to the async DB thread. */
    public ProfileSnapshot snapshot() {
        Map<String, ProfileSnapshot.ConditionEntry> condCopy = new java.util.LinkedHashMap<>();
        for (Map.Entry<String, ConditionState> e : conditions.entrySet()) {
            condCopy.put(e.getKey(), new ProfileSnapshot.ConditionEntry(e.getValue().level(), e.getValue().remainingSeconds()));
        }
        return new ProfileSnapshot(
                uuid,
                lastName,
                temperature,
                thirst,
                fatigue,
                tempBuffAmount,
                tempBuffTicks,
                Map.copyOf(condCopy),
                Map.copyOf(skillXp),
                Map.copyOf(bodyParts),
                scoreboardEnabled,
                actionBarEnabled,
                System.currentTimeMillis()
        );
    }

    public static PlayerProfile fromSnapshot(ProfileSnapshot snap) {
        PlayerProfile profile = new PlayerProfile(snap.uuid(), snap.lastName());
        profile.temperature = Numbers.clamp(snap.temperature(), 0.0, 100.0);
        profile.targetTemperature = profile.temperature;
        profile.thirst = Numbers.clamp(snap.thirst(), 0.0, 20.0);
        profile.fatigue = Numbers.clamp(snap.fatigue(), 0.0, 100.0);
        profile.tempBuffAmount = snap.tempBuffAmount();
        profile.tempBuffTicks = snap.tempBuffTicks();
        for (Map.Entry<String, ProfileSnapshot.ConditionEntry> e : snap.conditions().entrySet()) {
            profile.conditions.put(e.getKey(), new ConditionState(e.getValue().level(), e.getValue().remainingSeconds()));
        }
        profile.skillXp.putAll(snap.skillXp());
        if (snap.bodyParts() != null) {
            profile.bodyParts.putAll(snap.bodyParts());
        }
        profile.scoreboardEnabled = snap.scoreboardEnabled();
        profile.actionBarEnabled = snap.actionBarEnabled();
        profile.dirty = false;
        return profile;
    }

    /** Resets volatile survival state after death (keeps progression XP and preferences). */
    public void resetOnDeath() {
        temperature = 50.0;
        thirst = 20.0;
        fatigue = 0.0;
        tempBuffAmount = 0.0;
        tempBuffTicks = 0;
        conditions.clear();
        bodyParts.clear();
        dirty = true;
    }
}
