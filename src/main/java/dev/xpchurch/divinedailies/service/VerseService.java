package dev.xpchurch.divinedailies.service;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Supplier;
import java.util.logging.Logger;

/**
 * Verse of the day (spec §8). Data ships in the jar as verses.json, keyed by day of the year as
 * YouVersion numbers them; plugins/DivineDailies/verses.json overrides it. Runtime never calls
 * YouVersion.
 */
public final class VerseService {
    public static final String NO_VERSE = "No verse has been added for this day yet.";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEEE, MMMM d", Locale.US);

    public record Verse(String reference, String text) {}

    /** Everything a verse view shows for one day (addon DD.verseFor). */
    public record View(LocalDate date, String dateText, int daysBack, String reference, String text,
                       boolean canGoBack, boolean canGoForward) {
        public boolean isToday() {
            return daysBack == 0;
        }

        /** "TODAY  |  Monday, November 9" or just the date. */
        public String heading() {
            return isToday() ? "TODAY  |  " + dateText : dateText;
        }
    }

    private Map<Integer, Verse> days = Map.of();
    private String source = "";
    private String link = "https://www.bible.com";
    private String linkLabel = "www.bible.com";

    /** Loads the override file if present, else the bundled copy. Returns what was used. */
    public String load(Path override, Supplier<InputStream> bundled, Logger log) {
        if (Files.isRegularFile(override)) {
            try (Reader reader = Files.newBufferedReader(override, StandardCharsets.UTF_8)) {
                parse(reader);
                return override.toString();
            } catch (IOException | RuntimeException e) {
                log.warning("Couldn't read " + override + " (" + e.getMessage() + "); using the bundled verses.");
            }
        }
        try (InputStream in = bundled.get(); Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            parse(reader);
            return "bundled verses.json";
        } catch (IOException | RuntimeException e) {
            log.severe("Couldn't read the bundled verses.json: " + e.getMessage());
            days = Map.of();
            return "none";
        }
    }

    void parse(Reader reader) {
        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
        Map<Integer, Verse> parsed = new HashMap<>();
        for (Map.Entry<String, JsonElement> entry : root.getAsJsonObject("days").entrySet()) {
            int day = Integer.parseInt(entry.getKey());
            JsonArray pair = entry.getValue().getAsJsonArray();
            if (day >= 1 && day <= 366) parsed.put(day, new Verse(pair.get(0).getAsString(), pair.get(1).getAsString()));
        }
        days = Map.copyOf(parsed);
        source = text(root, "source", "");
        link = text(root, "link", "https://www.bible.com");
        linkLabel = text(root, "linkLabel", "www.bible.com");
    }

    private static String text(JsonObject root, String key, String fallback) {
        JsonElement value = root.get(key);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : fallback;
    }

    public int dayCount() {
        return days.size();
    }

    /** The credit line, e.g. "Verse of the Day: YouVersion  |  Text: King James Version  |". */
    public String source() {
        return source;
    }

    public String link() {
        return link;
    }

    public String linkLabel() {
        return linkLabel;
    }

    /**
     * The verse {@code daysBack} days before the player's open day. Players can look back
     * through January 1 of the open day's year, and never ahead of it.
     */
    public View view(LocalDate openDay, int daysBack) {
        LocalDate shown = openDay.minusDays(daysBack);
        Verse verse = days.get(shown.getDayOfYear());
        return new View(shown, DATE.format(shown), daysBack,
                verse == null ? "" : verse.reference(),
                verse == null ? NO_VERSE : verse.text(),
                shown.minusDays(1).getYear() == openDay.getYear(),
                daysBack > 0);
    }

    /**
     * Keeps a viewer on the same date when their open day changes (addon Verse.lua OnUpdate):
     * a viewer on today's verse moves to the new day; a past-day viewer stays put, so daysBack
     * goes up when the day moves forward and down (never below 0) when it moves back.
     */
    public static int adjustDaysBack(int daysBack, LocalDate oldOpenDay, LocalDate newOpenDay) {
        if (daysBack == 0 || oldOpenDay.equals(newOpenDay)) return daysBack;
        return Math.max(0, daysBack + (newOpenDay.isAfter(oldOpenDay) ? 1 : -1));
    }
}
