package com.aidrawcreate;

import org.bukkit.Material;

public record GeneratedResult(String name, String summary, Material material,
                              String mode, String ability, int radius, double power,
                              int durationSeconds) {
    public GeneratedResult(String name, String summary, Material material, String ability) {
        this(name, summary, material, "ITEM", ability, 4, 2.0, 8);
    }
}
