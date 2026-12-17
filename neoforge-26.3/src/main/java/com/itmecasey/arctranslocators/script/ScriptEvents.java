package com.itmecasey.arctranslocators.script;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Logger;

/** Listeners scripts put on what translocators do. Kept per script type, so a reload replaces its own and nothing else. */
public final class ScriptEvents {
    public static final List<String> NAMES = List.of("link", "unlink", "transfer");

    private record Listener(String type, String name, Consumer<Map<String, Object>> fn) {
    }

    private static final List<Listener> LISTENERS = new ArrayList<>();
    private static final Logger LOG = Logger.getLogger("arctranslocators");

    private ScriptEvents() {
    }

    static synchronized boolean on(String type, String name, Consumer<Map<String, Object>> fn) {
        if (!NAMES.contains(name)) {
            LOG.warning("Arc Translocators: there is no event named " + name);
            return false;
        }
        return LISTENERS.add(new Listener(type, name, fn));
    }

    public static synchronized void clear(String type) {
        LISTENERS.removeIf(listener -> listener.type.equals(type));
    }

    public static void fire(String name, String kind, int[] from, int[] to, String what, int amount) {
        List<Listener> now;
        synchronized (ScriptEvents.class) {
            if (LISTENERS.isEmpty()) {
                return;
            }
            now = List.copyOf(LISTENERS);
        }
        Map<String, Object> event = new LinkedHashMap<>();
        event.put("event", name);
        event.put("kind", kind);
        event.put("from", List.of(from[0], from[1], from[2]));
        event.put("to", List.of(to[0], to[1], to[2]));
        event.put("what", what);
        event.put("amount", amount);
        for (Listener listener : now) {
            if (listener.name.equals(name)) {
                try {
                    listener.fn.accept(event);
                } catch (RuntimeException | LinkageError e) {
                    LOG.warning("Arc Translocators: a script listener for " + name + " failed: " + e);
                }
            }
        }
    }
}
