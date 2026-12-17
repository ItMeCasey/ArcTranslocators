package com.itmecasey.arctranslocators.client;

import com.itmecasey.arceffects.core.Canvas;
import com.itmecasey.arceffects.core.Catalog;
import com.itmecasey.arceffects.core.Ctx;
import com.itmecasey.arceffects.core.V;
import com.itmecasey.arceffects.core.Spec;
import com.itmecasey.arceffects.core.Styles;
import com.itmecasey.arceffects.core.Tune;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Arc Effects has no path through points of our choosing: its "chain" draws every hop as its own beam. This wraps its beam
 * renderer so a chain marked with {@link #MARK} is drawn as one strand through all its anchors. If Arc Effects changes and
 * the wrap fails, the beams fall back to the plain chain.
 */
final class CurvedBeams {
    static final int MARK = 4242;

    private CurvedBeams() {
    }

    /** The water style rings out where a drip lands. Told that the ground is far below, its drips fall and never land. */
    private static Ctx withoutGround(Ctx c) {
        Ctx.World nowhere = (from, to) -> new Ctx.Hit(from.add(0, -100_000, 0), V.UP);
        return new Ctx(c.spec(), c.points(), c.age(), c.left(), c.seed(), nowhere, c.clock());
    }

    private static void shape(Method method, Canvas g, double spread, int halo, int body, int core) {
        try {
            method.invoke(g, 1.0, spread, halo, body, core);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings("unchecked")
    static void install() {
        try {
            Field field = Catalog.class.getDeclaredField("EFFECTS");
            field.setAccessible(true);
            Map<String, Catalog.Effect> effects = (Map<String, Catalog.Effect>) field.get(null);
            Catalog.Effect plain = effects.get("beam");
            Method shape = Canvas.class.getDeclaredMethod("shape", double.class, double.class, int.class, int.class, int.class);
            shape.setAccessible(true);
            effects.put("beam", (g, c) -> {
                Spec s = c.spec();
                if (s.count() != MARK || !s.path().equals("chain") || c.points().size() < 2) {
                    plain.draw(g, c);
                    return;
                }
                Tune tune = s.tune();
                double alpha = c.fade() * tune.strength();
                shape(shape, g, tune.spread(), tune.halo(), tune.body(), tune.core());
                Styles.ALL.get(s.style()).draw(g, s.style().equals("water") ? withoutGround(c) : c, c.points(), s.width(), alpha);
                shape(shape, g, 1, -1, -1, -1);
                g.spark(c.points().get(0), 0.22 * s.width(), c.color(), alpha);
                g.spark(c.points().get(c.points().size() - 1), 0.4 * s.width(), c.color(), alpha);
            });
        } catch (ReflectiveOperationException | RuntimeException e) {
            System.err.println("Arc Translocators: curved beams fall back to segments: " + e);
        }
    }
}
