package com.example.monsterchest;

import com.example.monsterchest.platform.Services;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/** Runtime configuration for stats, rare drops, dungeon spawning, and combat AI. */
public class MimicConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static MimicConfig instance;

    // Worldgen & Dungeon Spawning
    public boolean naturalStructureMimicEnabled = true;
    public float structureReplaceChance = 0.15f;
    public float dungeonExtraChestChance = 0.35f;

    // Health & Damage
    public double mimicMaxHealth = 24.0;
    public boolean biteUsePercentDamage = true;
    public float biteHealthFraction = 0.40f;
    public float biteFlatDamage = 8.0f;
    public int bitePoisonDurationTicks = 200;
    public int bitePoisonAmplifier = 1;
    public float tongueDamage = 2.0f;

    // Rare Drops & XP
    public float rareDropChance = 0.35f;
    public int rareDropRolls = 2;
    public int mimicExperienceReward = 15;

    // Combat AI & Ambush
    public boolean enableTongueGrapple = true;
    public boolean enableLungeDash = true;
    public boolean ambushRepackInPlace = true;

    public static Path getConfigPath() {
        return Services.PLATFORM.getConfigDirectory().resolve("monster_chest.json");
    }

    public static MimicConfig get() {
        if (instance == null) {
            load();
        }
        return instance;
    }

    public static void load() {
        Path path = getConfigPath();
        MimicConfig loaded = null;
        if (Files.exists(path)) {
            try (Reader reader = Files.newBufferedReader(path)) {
                loaded = GSON.fromJson(reader, MimicConfig.class);
            } catch (Exception e) {
                Constants.LOG.warn("Failed to read config {}, falling back to defaults", path, e);
            }
        }
        instance = loaded != null ? loaded : new MimicConfig();
        instance.sanitize();
        save();
    }

    public static void save() {
        if (instance == null) {
            return;
        }
        Path path = getConfigPath();
        try {
            Files.createDirectories(path.getParent());
            try (Writer writer = Files.newBufferedWriter(path)) {
                GSON.toJson(instance, writer);
            }
        } catch (IOException e) {
            Constants.LOG.warn("Failed to write config {}", path, e);
        }
    }

    private void sanitize() {
        structureReplaceChance = clampChance(structureReplaceChance, 0.15f);
        dungeonExtraChestChance = clampChance(dungeonExtraChestChance, 0.35f);
        rareDropChance = clampChance(rareDropChance, 0.35f);
        biteHealthFraction = clampChance(biteHealthFraction, 0.40f);

        if (Double.isNaN(mimicMaxHealth) || mimicMaxHealth < 1.0) {
            mimicMaxHealth = 1.0;
        } else if (mimicMaxHealth > 1024.0) {
            mimicMaxHealth = 1024.0;
        }
        if (Float.isNaN(biteFlatDamage) || biteFlatDamage < 0.0f) {
            biteFlatDamage = 0.0f;
        } else if (biteFlatDamage > 500.0f) {
            biteFlatDamage = 500.0f;
        }
        if (Float.isNaN(tongueDamage) || tongueDamage < 0.0f) {
            tongueDamage = 0.0f;
        } else if (tongueDamage > 100.0f) {
            tongueDamage = 100.0f;
        }
        bitePoisonDurationTicks = Math.max(0, Math.min(bitePoisonDurationTicks, 6000));
        bitePoisonAmplifier = Math.max(0, Math.min(bitePoisonAmplifier, 4));
        rareDropRolls = Math.max(0, Math.min(rareDropRolls, 16));
        mimicExperienceReward = Math.max(0, Math.min(mimicExperienceReward, 1000));
    }

    private static float clampChance(float value, float fallback) {
        if (Float.isNaN(value)) {
            return fallback;
        }
        return Math.max(0.0f, Math.min(1.0f, value));
    }
}
