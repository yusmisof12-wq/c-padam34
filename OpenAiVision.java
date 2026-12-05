package com.aidrawcreate;

import com.google.gson.*;
import org.bukkit.Material;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

public final class OpenAiVision {
    private final JavaPlugin plugin;
    private final Gson gson = new Gson();

    public OpenAiVision(JavaPlugin plugin) { this.plugin = plugin; }

    public boolean isConfigured() {
        String key = plugin.getConfig().getString("openai.api-key", "");
        return key != null && !key.isBlank() && !key.contains("PASTE_YOUR");
    }

    public CompletableFuture<GeneratedResult> analyze(byte[] png, String description) {
        return CompletableFuture.supplyAsync(() -> {
            try { return request(png, description); }
            catch (Exception ex) { throw new RuntimeException(ex); }
        });
    }

    private GeneratedResult request(byte[] png, String description) throws Exception {
        String key = plugin.getConfig().getString("openai.api-key", "").trim();
        String endpoint = plugin.getConfig().getString("openai.endpoint", "https://api.groq.com/openai/v1/responses");
        String model = plugin.getConfig().getString("openai.model", "qwen/qwen3.8-27b");
        int timeout = Math.max(10, plugin.getConfig().getInt("openai.timeout-seconds", 60)) * 1000;

        String prompt = "Minecraft Spigot 1.21 plugin designer. User request: " + description + "\n" +
          "Analyze the attached pixel drawing too. Return ONLY valid JSON, no markdown. " +
          "Choose exactly one mode: ITEM, ABILITY, STRUCTURE. ITEM means a real Minecraft tool/weapon/item. " +
          "ABILITY means an activatable power; it is activated by RIGHT CLICK with its generated ability token. " +
          "STRUCTURE means a small safe block build placed in front of the player on right click. " +
          "Do not turn an explicit ability request into an ordinary item. If user asks for a pickaxe, choose a real pickaxe material. " +
          "Allowed materials: WOODEN_PICKAXE, STONE_PICKAXE, IRON_PICKAXE, GOLDEN_PICKAXE, DIAMOND_PICKAXE, NETHERITE_PICKAXE, " +
          "WOODEN_SWORD, STONE_SWORD, IRON_SWORD, DIAMOND_SWORD, NETHERITE_SWORD, BLAZE_ROD, STICK, FEATHER, PAPER, SHIELD, BOW. " +
          "Allowed abilities: NONE, FAST_MINE, HAND_GRAB, AREA_BLAST, LIGHTNING, TELEPORT, HEAL, SPEED, JUMP, PARACHUTE, FIREBALL. " +
          "For pickaxe requests use FAST_MINE and a pickaxe material, never a stick. For hand stretching/grabbing use ABILITY + HAND_GRAB. " +
          "For surrounding explosion use ABILITY + AREA_BLAST. For structures use STRUCTURE + NONE. " +
          "radius must be 2..6, power 1..3, durationSeconds 3..15. Keep block damage off for AREA_BLAST. " +
          "JSON keys: name, summary, mode, material, ability, radius, power, durationSeconds. " +
          "Example: {\"name\":\"Dev Kazması\",\"summary\":\"Çok hızlı kazı yapar\",\"mode\":\"ITEM\",\"material\":\"NETHERITE_PICKAXE\",\"ability\":\"FAST_MINE\",\"radius\":4,\"power\":2,\"durationSeconds\":8}";

        String dataUrl = "data:image/png;base64," + Base64.getEncoder().encodeToString(png);
        JsonObject body = new JsonObject();
        body.addProperty("model", model);
        body.addProperty("instructions", "You are a Minecraft creation planner. Follow the user's request and output strict JSON only.");
        JsonArray input = new JsonArray();
        JsonObject message = new JsonObject(); message.addProperty("role", "user");
        JsonArray content = new JsonArray();
        JsonObject text = new JsonObject(); text.addProperty("type", "input_text"); text.addProperty("text", prompt);
        JsonObject image = new JsonObject(); image.addProperty("type", "input_image"); image.addProperty("detail", "high"); image.addProperty("image_url", dataUrl);
        content.add(text); content.add(image); message.add("content", content); input.add(message); body.add("input", input);

        HttpURLConnection connection = (HttpURLConnection) new URL(endpoint).openConnection();
        connection.setRequestMethod("POST"); connection.setDoOutput(true);
        connection.setConnectTimeout(timeout); connection.setReadTimeout(timeout);
        connection.setRequestProperty("Authorization", "Bearer " + key);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream out = connection.getOutputStream()) { out.write(gson.toJson(body).getBytes(StandardCharsets.UTF_8)); }
        int status = connection.getResponseCode();
        InputStream stream = status >= 200 && status < 300 ? connection.getInputStream() : connection.getErrorStream();
        String raw;
        try (stream) { raw = new String(stream.readAllBytes(), StandardCharsets.UTF_8); }
        connection.disconnect();
        if (status < 200 || status >= 300) throw new IOException("AI HTTP " + status + ": " + raw.substring(0, Math.min(700, raw.length())));

        JsonObject response = JsonParser.parseString(raw).getAsJsonObject();
        String output = extractText(response).trim().replaceAll("^```(?:json)?\\s*", "").replaceAll("\\s*```$", "");
        JsonObject obj = JsonParser.parseString(output).getAsJsonObject();
        String name = get(obj, "name", "AI Eşyası");
        String summary = get(obj, "summary", "AI tarafından oluşturuldu.");
        String mode = get(obj, "mode", "ITEM").toUpperCase(Locale.ROOT);
        String ability = get(obj, "ability", "NONE").toUpperCase(Locale.ROOT);
        String materialName = get(obj, "material", "PAPER").toUpperCase(Locale.ROOT);
        Material material;
        try { material = Material.valueOf(materialName); } catch (IllegalArgumentException ex) { material = Material.PAPER; }
        if (!mode.equals("ITEM") && !mode.equals("ABILITY") && !mode.equals("STRUCTURE")) mode = "ITEM";
        if (!allowedAbility(ability)) ability = "NONE";
        int radius = clamp(obj, "radius", 4, 2, 6);
        double power = Math.max(1, Math.min(3, obj.has("power") ? obj.get("power").getAsDouble() : 2));
        int duration = clamp(obj, "durationSeconds", 8, 3, 15);
        if (mode.equals("ABILITY")) material = Material.BLAZE_ROD;
        if (mode.equals("STRUCTURE")) { material = Material.PAPER; ability = "NONE"; }
        if (ability.equals("FAST_MINE") && !material.name().endsWith("PICKAXE")) material = Material.NETHERITE_PICKAXE;
        return new GeneratedResult(name, summary, material, mode, ability, radius, power, duration);
    }

    private String extractText(JsonObject response) throws IOException {
        if (response.has("output_text")) return response.get("output_text").getAsString();
        JsonArray output = response.getAsJsonArray("output");
        if (output != null) for (JsonElement item : output) {
            JsonObject obj = item.getAsJsonObject(); JsonArray content = obj.getAsJsonArray("content");
            if (content != null) for (JsonElement part : content) {
                JsonObject p = part.getAsJsonObject();
                if (p.has("text")) return p.get("text").getAsString();
            }
        }
        throw new IOException("AI yanıtında metin bulunamadı: " + response);
    }
    private String get(JsonObject o, String k, String d) { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : d; }
    private int clamp(JsonObject o, String k, int d, int min, int max) { int v = o.has(k) ? o.get(k).getAsInt() : d; return Math.max(min, Math.min(max, v)); }
    private boolean allowedAbility(String a) { return switch (a) { case "NONE", "FAST_MINE", "HAND_GRAB", "AREA_BLAST", "LIGHTNING", "TELEPORT", "HEAL", "SPEED", "JUMP", "PARACHUTE", "FIREBALL" -> true; default -> false; }; }
}
