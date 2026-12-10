package com.example.spotifylyrics;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SpotifyLyricsClient implements ClientModInitializer {
    private static final String MOD_ID = "spotifylyrics";
    private static final Pattern WORD_CUE =
        Pattern.compile("<(\\d{1,2}):(\\d{2})\\.(\\d{2,3})>([^<]+)");

    private static final KeyMapping TOGGLE = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.spotifylyrics.toggle", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_O, KeyMapping.Category.MISC)
    );
    private static final KeyMapping BIGGER = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.spotifylyrics.bigger", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_RIGHT_BRACKET, KeyMapping.Category.MISC)
    );
    private static final KeyMapping SMALLER = KeyMappingHelper.registerKeyMapping(
        new KeyMapping("key.spotifylyrics.smaller", InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_LEFT_BRACKET, KeyMapping.Category.MISC)
    );

    private record WordCue(long timeMs, String word) {}

    private static boolean visible = true;
    private static float scale = 1.0f;
    private static List<WordCue> cues = List.of();
    private static Path cueFile;
    private static long lastLoadedModified;
    private static long playbackStartMs;
    private static boolean clockStarted;

    @Override
    public void onInitializeClient() {
        cueFile = Minecraft.getInstance().gameDirectory.toPath()
            .resolve("config").resolve("spotifylyrics.lrc");
        loadCues();

        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (TOGGLE.consumeClick()) visible = !visible;
            while (BIGGER.consumeClick()) scale = Math.min(3.0f, scale + 0.1f);
            while (SMALLER.consumeClick()) scale = Math.max(0.5f, scale - 0.1f);

            // Reload edited cue files without restarting Minecraft.
            if (System.currentTimeMillis() - lastFileCheck > 1200) {
                lastFileCheck = System.currentTimeMillis();
                try {
                    if (Files.exists(cueFile)
                        && Files.getLastModifiedTime(cueFile).toMillis() > lastLoadedModified) {
                        loadCues();
                        playbackStartMs = System.currentTimeMillis();
                        clockStarted = true;
                    }
                } catch (IOException ignored) {
                    // Keep the last valid cue list.
                }
            }
        });

        HudElementRegistry.attachElementBefore(
            VanillaHudElements.CHAT,
            ResourceLocation.fromNamespaceAndPath(MOD_ID, "timed_floating_words"),
            SpotifyLyricsClient::render
        );
    }

    private static long lastFileCheck;

    private static void loadCues() {
        try {
            Files.createDirectories(cueFile.getParent());
            if (Files.notExists(cueFile)) {
                Files.writeString(cueFile,
                    "# Word-timed text example. Replace with text you own or are licensed to display.\\n"
                    + "<00:00.00>Example <00:00.65>words <00:01.30>appear <00:02.00>one <00:02.35>at <00:02.65>a <00:02.90>time",
                    StandardCharsets.UTF_8);
            }

            List<WordCue> parsed = new ArrayList<>();
            for (String line : Files.readAllLines(cueFile, StandardCharsets.UTF_8)) {
                if (line.isBlank() || line.stripLeading().startsWith("#")) continue;
                Matcher matcher = WORD_CUE.matcher(line);
                while (matcher.find()) {
                    long minutes = Long.parseLong(matcher.group(1));
                    long seconds = Long.parseLong(matcher.group(2));
                    String fraction = matcher.group(3);
                    long millis = Long.parseLong(fraction) * (fraction.length() == 2 ? 10 : 1);
                    String word = matcher.group(4).trim();
                    if (!word.isEmpty()) {
                        parsed.add(new WordCue((minutes * 60 + seconds) * 1000 + millis, word));
                    }
                }
            }
            parsed.sort(Comparator.comparingLong(WordCue::timeMs));
            cues = List.copyOf(parsed);
            lastLoadedModified = Files.getLastModifiedTime(cueFile).toMillis();
            playbackStartMs = System.currentTimeMillis();
            clockStarted = true;
        } catch (IOException | NumberFormatException exception) {
            cues = List.of();
        }
    }

    private static void render(GuiGraphicsExtractor graphics, DeltaTracker tickCounter) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!visible || minecraft.player == null || minecraft.options.hideGui || cues.isEmpty()) return;
        if (!clockStarted) {
            playbackStartMs = System.currentTimeMillis();
            clockStarted = true;
        }

        long elapsed = System.currentTimeMillis() - playbackStartMs;
        int currentIndex = -1;
        for (int i = 0; i < cues.size(); i++) {
            if (cues.get(i).timeMs() <= elapsed) currentIndex = i;
            else break;
        }

        // Past words disappear. Only the currently timed word is drawn and highlighted.
        if (currentIndex < 0) return;
        WordCue current = cues.get(currentIndex);
        int width = minecraft.getWindow().getGuiScaledWidth();
        int height = minecraft.getWindow().getGuiScaledHeight();

        double seconds = System.currentTimeMillis() / 1000.0;
        double phase = currentIndex * 1.37;
        int x = (int) (width * (0.5 + 0.30 * Math.sin(seconds * 0.42 + phase)));
        int y = (int) (height * (0.5 + 0.30 * Math.cos(seconds * 0.34 + phase)));
        int textWidth = minecraft.font.width(current.word());
        x = Math.max(6, Math.min(width - textWidth - 6, x - textWidth / 2));
        y = Math.max(6, Math.min(height - 14, y));

        graphics.pose().pushMatrix();
        graphics.pose().scale(scale, scale);
        int drawX = Math.round(x / scale);
        int drawY = Math.round(y / scale);
        int scaledWidth = minecraft.font.width(current.word());

        // Gold background and bright text mark the word currently being shown.
        graphics.fill(drawX - 5, drawY - 4, drawX + scaledWidth + 5, drawY + 13, 0xCCB87900);
        graphics.text(minecraft.font, current.word(), drawX, drawY, 0xFFFFFF55, true);
        graphics.pose().popMatrix();
    }
}
