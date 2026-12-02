package wakaba.hiiro.fuckrainmelody.eot;

import net.minecraft.Util;
import net.minecraft.world.level.border.WorldBorder;

import java.util.Map;
import java.util.WeakHashMap;

public final class EndOfTimeBorderClock {
    private static final Map<WorldBorder, Long> FROZEN = new WeakHashMap<>();

    private EndOfTimeBorderClock() {}

    public interface Lerp {
        void endoftime$shift(long millis);
    }

    public static synchronized void freeze(WorldBorder border) {
        FROZEN.putIfAbsent(border, Util.getMillis());
    }

    public static synchronized void thaw(WorldBorder border) {
        Long start = FROZEN.remove(border);
        if (start != null && border.extent instanceof Lerp lerp) lerp.endoftime$shift(Util.getMillis() - start);
    }

    public static synchronized long time(WorldBorder border) {
        return FROZEN.getOrDefault(border, Util.getMillis());
    }
}
