package invtweaks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.core.io.WritingMode;
import com.electronwill.nightconfig.toml.TomlFormat;
import invtweaks.InvTweaksMod;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Stands in for NeoForge's ModConfigSpec, and reads and writes the same config file.
 */
public class ConfigSpec {
    private final List<ConfigValue<?>> values;
    private final Map<List<String>, String> sectionComments;
    private CommentedConfig config = newConfig();
    private Path file;
    private FileTime lastModified;

    private ConfigSpec(List<ConfigValue<?>> values, Map<List<String>, String> sectionComments) {
        this.values = values;
        this.sectionComments = sectionComments;
        values.forEach(value -> value.spec = this);
    }

    private static CommentedConfig newConfig() {
        return CommentedConfig.of(LinkedHashMap::new, TomlFormat.instance());
    }

    public boolean isLoaded() {
        return file != null;
    }

    public void load(Path path) {
        file = path;
        read();
    }

    /** @return whether the file was edited since it was last read or written */
    public boolean reloadIfChanged() {
        if (file == null || !Files.exists(file) || modified().equals(lastModified)) {
            return false;
        }
        read();
        return true;
    }

    private void read() {
        boolean exists = Files.exists(file);
        CommentedConfig read = newConfig();
        if (exists) {
            lastModified = modified();
            try (var reader = Files.newBufferedReader(file)) {
                TomlFormat.instance().createParser().parse(reader, read, com.electronwill.nightconfig.core.io.ParsingMode.REPLACE);
            } catch (IOException | RuntimeException e) {
                // Leave the file alone, so that a typo doesn't cost anyone their settings
                InvTweaksMod.LOGGER.error("Could not read {}, keeping the current settings", file, e);
                return;
            }
        }
        config = read;
        boolean corrected = !exists;
        for (ConfigValue<?> value : values) {
            corrected |= value.read(config);
        }
        if (corrected) {
            save();
        }
    }

    private void save() {
        if (file == null) {
            return;
        }
        for (ConfigValue<?> value : values) {
            config.set(value.path, value.encoded());
            if (value.comment != null) {
                config.setComment(value.path, value.comment);
            }
        }
        sectionComments.forEach(config::setComment);
        try {
            Files.createDirectories(file.getParent());
            TomlFormat.instance().createWriter().write(config, file, WritingMode.REPLACE);
        } catch (IOException | RuntimeException e) {
            InvTweaksMod.LOGGER.error("Could not save {}", file, e);
        }
        lastModified = modified();
    }

    private FileTime modified() {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException e) {
            return FileTime.fromMillis(0);
        }
    }

    public static class ConfigValue<T> implements Supplier<T> {
        private final List<String> path;
        private final String comment;
        private final Function<Object, T> decoder;
        private final Function<T, Object> encoder;
        private final T defaultValue;
        private volatile T value;
        private ConfigSpec spec;

        /** @param decoder turns what is in the file into a value, or null if it is not valid */
        ConfigValue(List<String> path, String comment, T defaultValue, Function<Object, T> decoder, Function<T, Object> encoder) {
            this.path = path;
            this.comment = comment;
            this.decoder = decoder;
            this.encoder = encoder;
            this.defaultValue = defaultValue;
            this.value = defaultValue;
        }

        private boolean read(Config config) {
            Object raw = config.get(path);
            T decoded = raw == null ? null : decoder.apply(raw);
            value = decoded == null ? defaultValue : decoded;
            return decoded == null || !encoder.apply(decoded).equals(raw);
        }

        private Object encoded() {
            return encoder.apply(value);
        }

        @Override
        public T get() {
            return value;
        }

        public void set(T newValue) {
            value = newValue;
        }

        public void save() {
            spec.save();
        }
    }

    public static class BooleanValue extends ConfigValue<Boolean> {
        BooleanValue(List<String> path, String comment, boolean defaultValue) {
            super(path, comment, defaultValue, raw -> raw instanceof Boolean b ? b : null, value -> value);
        }
    }

    public static class IntValue extends ConfigValue<Integer> {
        IntValue(List<String> path, String comment, int defaultValue, int min, int max) {
            super(path, comment, defaultValue,
                    raw -> raw instanceof Number n && n.intValue() >= min && n.intValue() <= max ? n.intValue() : null,
                    value -> value);
        }
    }

    public static class EnumValue<E extends Enum<E>> extends ConfigValue<E> {
        EnumValue(List<String> path, String comment, E defaultValue) {
            super(path, comment, defaultValue, raw -> {
                for (E constant : defaultValue.getDeclaringClass().getEnumConstants()) {
                    if (constant.name().equalsIgnoreCase(String.valueOf(raw))) {
                        return constant;
                    }
                }
                return null;
            }, value -> value.name().toUpperCase(Locale.ROOT));
        }
    }

    public static class Builder {
        private final Deque<String> section = new ArrayDeque<>();
        private final List<ConfigValue<?>> values = new ArrayList<>();
        private final Map<List<String>, String> sectionComments = new LinkedHashMap<>();
        private String comment;

        public Builder comment(String... lines) {
            comment = " " + String.join("\n ", lines);
            return this;
        }

        public Builder push(String name) {
            section.addLast(name);
            String text = takeComment();
            if (text != null) {
                sectionComments.put(List.copyOf(section), text);
            }
            return this;
        }

        public Builder pop() {
            section.removeLast();
            return this;
        }

        public BooleanValue define(String name, boolean defaultValue) {
            return add(new BooleanValue(path(name), takeComment(), defaultValue));
        }

        public IntValue defineInRange(String name, int defaultValue, int min, int max) {
            return add(new IntValue(path(name), takeComment(), defaultValue, min, max));
        }

        public <E extends Enum<E>> EnumValue<E> defineEnum(String name, E defaultValue) {
            return add(new EnumValue<>(path(name), takeComment(), defaultValue));
        }

        public <T> ConfigValue<List<? extends T>> defineList(String name, List<? extends T> defaultValue, Predicate<Object> valid) {
            return list(name, defaultValue, valid, false);
        }

        public <T> ConfigValue<List<? extends T>> defineListAllowEmpty(String name, List<? extends T> defaultValue, Supplier<T> newElement, Predicate<Object> valid) {
            return list(name, defaultValue, valid, true);
        }

        @SuppressWarnings("unchecked")
        private <T> ConfigValue<List<? extends T>> list(String name, List<? extends T> defaultValue, Predicate<Object> valid, boolean allowEmpty) {
            return add(new ConfigValue<List<? extends T>>(path(name), takeComment(), defaultValue, raw -> {
                if (!(raw instanceof List<?> elements)) {
                    return null;
                }
                List<T> kept = (List<T>) elements.stream().filter(valid).toList();
                return kept.isEmpty() && !allowEmpty ? null : kept;
            }, value -> value));
        }

        private List<String> path(String name) {
            List<String> path = new ArrayList<>(section);
            path.add(name);
            return List.copyOf(path);
        }

        private String takeComment() {
            String taken = comment;
            comment = null;
            return taken;
        }

        private <V extends ConfigValue<?>> V add(V value) {
            values.add(value);
            return value;
        }

        public ConfigSpec build() {
            return new ConfigSpec(values, sectionComments);
        }
    }
}
