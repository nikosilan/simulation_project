package simu.model;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

// Reads settings from config/festival.properties and checks their values.
public final class FestivalConfig {
    private final Properties properties;

    private FestivalConfig(Properties properties) {
        this.properties = properties;
    }

    // the path is relative to the folder the program is started from
    public static FestivalConfig load() throws IOException {
        Path path = Path.of("config", "festival.properties");
        Properties properties = new Properties();

        try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }

        return new FestivalConfig(properties);
    }

    public static FestivalConfig fromProperties(Properties properties) {
        return new FestivalConfig(properties);
    }

    public boolean has(String key) {
        String value = properties.getProperty(key);
        return value != null && !value.isBlank();
    }

    // decimal, must be above 0
    public double getPositiveDouble(String key) {
        String text = requiredValue(key);
        final double value;

        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for " + key + ": " + text, e);
        }

        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException(key + " must be a positive number");
        }

        return value;
    }

    // decimal, 0 is fine
    public double getNonNegativeDouble(String key) {
        String text = requiredValue(key);
        final double value;

        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for " + key + ": " + text, e);
        }

        if (!Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(key + " cannot be negative");
        }

        return value;
    }

    // whole number, must be above 0
    public int getPositiveInt(String key) {
        int value = parseInt(key);

        if (value <= 0) {
            throw new IllegalArgumentException(key + " must be greater than zero");
        }

        return value;
    }

    // whole number, 0 is fine
    public int getNonNegativeInt(String key) {
        int value = parseInt(key);

        if (value < 0) {
            throw new IllegalArgumentException(key + " cannot be negative");
        }

        return value;
    }

    // long so that big seeds fit
    public long getLong(String key) {
        String text = requiredValue(key);

        try {
            return Long.parseLong(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + key + ": " + text, e);
        }
    }

    // probability, 0 to 1
    public double getProbability(String key) {
        String text = requiredValue(key);
        final double value;

        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid number for " + key + ": " + text, e);
        }

        if (!(value >= 0 && value <= 1)) {
            throw new IllegalArgumentException(key + " must be between 0 and 1");
        }

        return value;
    }

    // comma-separated list, for example the bar product ids
    public List<String> getStringList(String key) {
        List<String> items = new ArrayList<>();
        for (String item : requiredValue(key).split(",")) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                items.add(trimmed);
            }
        }

        if (items.isEmpty()) {
            throw new IllegalArgumentException(key + " must contain at least one item");
        }

        return items;
    }

    private int parseInt(String key) {
        String text = requiredValue(key);

        try {
            return Integer.parseInt(text);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for " + key + ": " + text, e);
        }
    }

    // Finds a setting and reports an error if it is missing or blank.
    private String requiredValue(String key) {
        String value = properties.getProperty(key);

        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Missing required configuration property: " + key);
        }

        return value.trim();
    }
}