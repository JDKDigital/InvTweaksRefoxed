package invtweaks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import invtweaks.InvTweaksMod;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;

import org.jspecify.annotations.Nullable;
import java.util.stream.IntStream;

public class ContOverride {
    private final int x;
    private final int y;
    private final @Nullable IntList sortRange;
    private final String sortRangeSpec;

    public ContOverride(int x, int y, String sortRangeSpec) {
        this.x = x;
        this.y = y;
        this.sortRangeSpec = sortRangeSpec;
        this.sortRange = parseSortRange(sortRangeSpec);
    }

    private static @Nullable IntList parseSortRange(String spec) {
        if (spec.equalsIgnoreCase(InvTweaksConfig.NO_SPEC_OVERRIDE)) {
            return null;
        }
        if (spec.isBlank()) {
            return IntLists.EMPTY_LIST;
        }
        IntList result = new IntArrayList();
        try {
            for (String part : spec.split("\\s*,\\s*")) {
                String[] bounds = part.trim().split("\\s*-\\s*", 2);
                int start = Integer.parseInt(bounds[0]);
                int end = bounds.length == 2 ? Integer.parseInt(bounds[1]) : start;
                IntStream.rangeClosed(start, end).forEach(result::add);
            }
        } catch (NumberFormatException e) {
            InvTweaksMod.LOGGER.warn("Invalid sortRange, sorting disabled for that container: {}", spec);
            return IntLists.EMPTY_LIST;
        }
        return result;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }

    public @Nullable IntList getSortRange() {
        return sortRange;
    }

    public boolean isSortDisabled() {
        return sortRange != null && sortRange.isEmpty();
    }

    public CommentedConfig toConfig(String contClass) {
        CommentedConfig result = CommentedConfig.inMemory();
        result.set("containerClass", contClass);
        if (x != InvTweaksConfig.NO_POS_OVERRIDE) {
            result.set("x", x);
        }
        if (y != InvTweaksConfig.NO_POS_OVERRIDE) {
            result.set("y", y);
        }
        if (!sortRangeSpec.equalsIgnoreCase(InvTweaksConfig.NO_SPEC_OVERRIDE)) {
            result.set("sortRange", sortRangeSpec);
        }
        return result;
    }
}
