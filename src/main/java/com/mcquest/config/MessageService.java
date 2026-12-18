package com.mcquest.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads localized MiniMessage templates and renders messages safely.
 */
public final class MessageService {
    private static final MiniMessage MM = MiniMessage.miniMessage();
    private final Map<String, String> messages;

    private MessageService(Map<String, String> messages) {
        this.messages = Collections.unmodifiableMap(messages);
    }

    public static MessageService load(Path messageFile) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();
        try (Reader reader = Files.newBufferedReader(messageFile, StandardCharsets.UTF_8)) {
            yaml.load(reader);
        }
        Map<String, String> map = new HashMap<>();
        for (String key : yaml.getKeys(false)) {
            String value = yaml.getString(key);
            if (value != null) {
                map.put(key, value);
            }
        }
        return new MessageService(map);
    }

    public static MessageService fromMap(Map<String, String> messages) {
        return new MessageService(new HashMap<>(messages));
    }

    public String raw(String key) {
        return messages.getOrDefault(key, key);
    }

    public String raw(String key, String fallback) {
        return messages.getOrDefault(key, fallback);
    }

    public Component format(String key, Map<String, String> placeholders) {
        return format(key, true, placeholders);
    }

    public Component format(String key, boolean withPrefix, Map<String, String> placeholders) {
        String template = raw(key);
        String prefix = withPrefix ? messages.getOrDefault("prefix", "") : "";
        TagResolver[] resolvers = placeholders.entrySet().stream()
                .map(entry -> Placeholder.unparsed(entry.getKey(), entry.getValue()))
                .toArray(TagResolver[]::new);
        return MM.deserialize(prefix + template, resolvers);
    }

    public Component parseRich(String miniMessageText) {
        return MM.deserialize(miniMessageText);
    }

    public Component parseRich(String miniMessageText, Map<String, String> placeholders) {
        TagResolver[] resolvers = placeholders.entrySet().stream()
                .map(entry -> Placeholder.unparsed(entry.getKey(), entry.getValue()))
                .toArray(TagResolver[]::new);
        return MM.deserialize(miniMessageText, resolvers);
    }
}
