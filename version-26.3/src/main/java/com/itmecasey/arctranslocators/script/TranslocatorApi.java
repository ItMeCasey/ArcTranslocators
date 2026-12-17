package com.itmecasey.arctranslocators.script;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/** The {@code ArcTranslocators} global for scripts. */
public final class TranslocatorApi {
    /** Reads the running world; the mod sets one while a server runs. */
    public interface Reader {
        List<Map<String, Object>> at(String dimension, int x, int y, int z);
    }

    private static volatile Reader reader;
    private final String type;

    public TranslocatorApi(String type) {
        this.type = type;
    }

    public static void read(Reader with) {
        reader = with;
    }

    /** Calls {@code fn} with {@code {event, kind, from, to, what, amount}}; false if there is no such event. */
    public boolean on(String event, Consumer<Map<String, Object>> fn) {
        return ScriptEvents.on(type, event, fn);
    }

    public List<String> events() {
        return ScriptEvents.NAMES;
    }

    public void clearListeners() {
        ScriptEvents.clear(type);
    }

    /** The translocators in that block space of the overworld; empty when there are none or it is not loaded. */
    public List<Map<String, Object>> at(int x, int y, int z) {
        return at("minecraft:overworld", x, y, z);
    }

    public List<Map<String, Object>> at(String dimension, int x, int y, int z) {
        Reader r = reader;
        return r == null ? List.of() : r.at(dimension, x, y, z);
    }
}
