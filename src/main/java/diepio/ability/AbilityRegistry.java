package diepio.ability;

import arc.struct.Seq;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Registry of all abilities. Adding a new ability does not require changes to
 * the ability package: concrete content registers itself via {@link #register}.
 */
public final class AbilityRegistry {
    private static final Map<String, AbilityDefinition> abilities = new LinkedHashMap<>();
    private static boolean initialized;

    private AbilityRegistry() {}

    public static synchronized void init() {
        if (initialized) return;
        initialized = true;
    }

    public static synchronized void register(AbilityDefinition definition) {
        if (definition == null || definition.id == null || definition.id.isBlank()) return;
        abilities.put(definition.id, definition);
    }

    public static synchronized AbilityDefinition get(String id) {
        init();
        return id == null ? null : abilities.get(id);
    }

    public static synchronized Collection<AbilityDefinition> all() {
        init();
        return Collections.unmodifiableCollection(abilities.values());
    }

    public static synchronized Seq<AbilityDefinition> allSeq() {
        init();
        return new Seq<>(abilities.values().toArray(new AbilityDefinition[0]));
    }

    public static synchronized void clear() {
        abilities.clear();
        initialized = false;
    }
}
