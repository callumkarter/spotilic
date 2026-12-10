# SpotifyLyrics – timed floating text (Fabric)

This is a client-side Minecraft HUD mod starter for Minecraft 26.4 + Fabric.

## Timed word display

- Words float around the HUD as you look around.
- Only the current word is shown; once its timestamp passes, it disappears.
- The current word is highlighted in gold.
- `O` toggles the overlay.
- `]` increases text size; `[` decreases it.
- Edits to the cue file are reloaded automatically.

## Important: Spotify and lyric sources

This project does **not** connect to Spotify or retrieve song lyrics. Spotify's standard playback API does not provide full lyrics, and Spotify's developer rules restrict synchronising Spotify audio with visual media. To use real song lyrics, you would need a provider and licence that explicitly allow word-timed display in a game.

The mod reads a local word-timing file. Use only text you wrote, public-domain text, or text you have permission and a licence to display.

## Word timing file

After the first run, edit `config/spotifylyrics.lrc`. Each word needs a timestamp in this format:

```text
<00:00.00>First <00:00.60>word <00:01.20>appears <00:01.90>here
<00:02.50>Next <00:03.00>line
```

Timestamp format is `<minutes:seconds.hundredths>` (for example `<00:03.25>` means 3.25 seconds from the start). The mod uses elapsed time from when the file is loaded/reloaded as its playback clock. It is **not synchronised to Spotify**. If you edit the file, the timing restarts from zero.

## Requirements

- Minecraft 26.4
- Java 25 JDK
- Fabric Loader 0.20.1
- Fabric API 0.167.0+26.4
- Gradle 9.8

## Build

1. Install Java 25 and Gradle 9.8.
2. Open the folder in IntelliJ IDEA or another Java IDE.
3. Run `gradle build`.
4. Find the JAR in `build/libs/`.
5. Put it in your Minecraft `mods` folder with Fabric API installed.

This is source code, not a prebuilt or verified release JAR. Test it in a separate Minecraft profile.
