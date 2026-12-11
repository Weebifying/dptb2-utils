package weebify.dptb2utils.utils;

import weebify.dptb2utils.DPTB2Utils;

import java.lang.reflect.Method;
import java.util.List;

/**
 * PolyPatcher caches every rendered string as a display list, keyed by the text and base colour only.
 * Our §x/§y/§z colours come from the config, so they aren't part of that key: once a line is cached it keeps
 * the colour it was compiled with. Clearing Patcher's cache when those colours change forces a re-render.
 * Does nothing when Patcher isn't installed.
 */
public final class PatcherFontCache {
    private static boolean resolved = false;
    private static Method getInstances;
    private static Method invalidateAll;

    private PatcherFontCache() {}

    public static void invalidate() {
        if (!resolved) {
            resolved = true;
            try {
                Class<?> clazz = Class.forName("club.sk1er.patcher.util.enhancement.text.EnhancedFontRenderer", false, PatcherFontCache.class.getClassLoader());
                getInstances = clazz.getMethod("getInstances");
                invalidateAll = clazz.getMethod("invalidateAll");
            } catch (Throwable t) {
                getInstances = null; // no Patcher
            }
        }
        if (getInstances == null) return;

        try {
            for (Object renderer : (List<?>) getInstances.invoke(null)) {
                invalidateAll.invoke(renderer);
            }
        } catch (Throwable t) {
            DPTB2Utils.LOGGER.warn("Couldn't clear Patcher's font cache", t);
        }
    }
}
