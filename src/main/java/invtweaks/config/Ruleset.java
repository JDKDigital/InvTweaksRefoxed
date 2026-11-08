package invtweaks.config;

import invtweaks.InvTweaksMod;
import invtweaks.util.Utils;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import it.unimi.dsi.fastutil.ints.IntLists;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Ruleset {
    private final Map<String, IntList> compiledRules = new LinkedHashMap<>();
    private final IntList compiledFallbackRules = new IntArrayList(Utils.gridSpecToSlots("A1-D9", false));

    public Ruleset(List<? extends String> rules) {
        for (String rule : rules) {
            String[] parts = rule.split("\\s+", 2);
            if (parts.length != 2) {
                InvTweaksMod.LOGGER.warn("Syntax error in rule: {}", rule);
                continue;
            }
            try {
                compiledRules
                        .computeIfAbsent(parts[1], k -> new IntArrayList())
                        .addAll(IntArrayList.wrap(Utils.gridSpecToSlots(parts[0], false)));
                if (parts[1].equals("/OTHER")) {
                    compiledFallbackRules.clear();
                    compiledFallbackRules.addAll(IntArrayList.wrap(Utils.gridSpecToSlots(parts[0], true)));
                }
            } catch (IllegalArgumentException e) {
                InvTweaksMod.LOGGER.warn("Bad slot target: {}", parts[0]);
            }
        }
    }

    public IntList slots(String category) {
        return compiledRules.getOrDefault(category, IntLists.EMPTY_LIST);
    }

    public IntList sortedSlots(String... categories) {
        IntList result = new IntArrayList();
        for (String category : categories) {
            result.addAll(slots(category));
        }
        result.sort(null);
        return result;
    }

    public IntList fallbackSlots() {
        IntList result = new IntArrayList(slots("/OTHER"));
        result.addAll(compiledFallbackRules);
        return result;
    }
}
