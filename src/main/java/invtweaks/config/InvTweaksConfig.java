package invtweaks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.google.common.collect.ImmutableMap;
import invtweaks.InvTweaksMod;
import invtweaks.network.PacketUpdateConfig;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.ModConfigSpec;

import org.jspecify.annotations.Nullable;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

public class InvTweaksConfig {
    public static final ModConfigSpec CLIENT_CONFIG;
    public static final int NO_POS_OVERRIDE = -1418392593;

    public static final String NO_SPEC_OVERRIDE = "default";
    public static final Map<String, Category> DEFAULT_CATS =
            ImmutableMap.<String, Category>builder()
                    .put("sword", new Category("/tag:minecraft:swords"))
                    .put("axe", new Category("/tag:minecraft:axes"))
                    .put("pickaxe", new Category("/tag:minecraft:pickaxes"))
                    .put("shovel", new Category("/tag:minecraft:shovels"))
                    .put("hoe", new Category("/tag:minecraft:hoes"))
                    .put(
                            "acceptableFood",
                            new Category(
                                    String.format(
                                            "/isFood:; !%s; !%s; !%s; !%s",
                                            BuiltInRegistries.ITEM.getKey(Items.ROTTEN_FLESH),
                                            BuiltInRegistries.ITEM.getKey(Items.SPIDER_EYE),
                                            BuiltInRegistries.ITEM.getKey(Items.POISONOUS_POTATO),
                                            BuiltInRegistries.ITEM.getKey(Items.PUFFERFISH))))
                    .put("torch", new Category(BuiltInRegistries.ITEM.getKey(Items.TORCH).toString()))
                    .put("cheapBlocks", new Category("/tag:c:cobblestones", "/tag:minecraft:dirt"))
                    .put("blocks", new Category("/instanceof:net.minecraft.world.item.BlockItem"))
                    .build();
    public static final List<String> DEFAULT_RAW_RULES = Arrays.asList("D /LOCKED", "A1-C9 /OTHER");
    public static final Ruleset DEFAULT_RULES = new Ruleset(DEFAULT_RAW_RULES);
    public static final Map<String, ContOverride> DEFAULT_CONT_OVERRIDES =
            ImmutableMap.<String, ContOverride>builder()
                    .put("appeng.client.gui.implementations.*Screen", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("appeng.client.gui.me.items.*Screen", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("de.mari_023.ae2wtlib.wct.*Screen", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("de.mari_023.ae2wtlib.wet.*Screen", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.github.glodblock.epp.client.gui.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("org.cyclops.integrateddynamics.inventory.container.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("org.cyclops.integratedterminals.inventory.container.ContainerTerminalStoragePart", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.refinedmods.refinedstorage.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("net.p3pp3rf1y.sophisticatedbackpacks.common.gui.BackpackContainer", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("net.p3pp3rf1y.sophisticatedstorage.common.gui.StorageContainerMenu", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("tfar.craftingstation.CraftingStationMenu", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("tfar.dankstorage.container.DankContainers", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE,""))
                    .put("mcjty.rftoolsutility.modules.crafter.blocks.CrafterContainer", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("gripe._90.megacells.menu.MEGAInterfaceMenu", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("cofh.thermal.core.client.gui.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("ironfurnaces.gui.furnaces.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, "0-45"))
                    .put("com.direwolf20.justdirethings.client.screens.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.direwolf20.laserio.client.screens.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.glodblock.github.extendedae.client.gui.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("cy.jdkdigital.productivebees.container.gui.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("cy.jdkdigital.productivetrees.inventory.screen.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.stal111.forbidden_arcanus.client.gui.screen.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("aztech.modern_industrialization.*.gui.*Screen", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("net.pedroksl.advanced_ae.client.gui.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("tv.soaryn.xycraft.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.mrbysco.forcecraft.menu.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("net.chococraft.forge.common.inventory.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("com.enderio.machines.common.blocks.*Menu", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("thedarkcolour.gendustry.menu.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .put("se.mickelus.tetra.blocks.workbench.*", new ContOverride(NO_POS_OVERRIDE, NO_POS_OVERRIDE, ""))
                    .build();

    private static final ModConfigSpec.ConfigValue<List<? extends UnmodifiableConfig>> CATS;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> RULES;
    private static final ModConfigSpec.BooleanValue ENABLE_DEBUG;
    private static final ModConfigSpec.BooleanValue ENABLE_AUTOREFILL;
    private static final ModConfigSpec.ConfigValue<List<? extends String>> AUTOREFILL_EXCLUDE;
    private static final ModConfigSpec.BooleanValue ENABLE_QUICKVIEW;
    private static final ModConfigSpec.IntValue ENABLE_SORT;
    private static final ModConfigSpec.IntValue ENABLE_BUTTONS;
    private static final ModConfigSpec.BooleanValue ENABLE_QUICK_STACK;
    private static final ModConfigSpec.BooleanValue ENABLE_THROW_ALL;
    private static final ModConfigSpec.EnumValue<SortOrder> SORT_ORDER;
    private static final ModConfigSpec.ConfigValue<List<? extends UnmodifiableConfig>> CONT_OVERRIDES;
    private static final Map<UUID, Map<String, Category>> playerToCats = new HashMap<>();
    private static final Map<UUID, Ruleset> playerToRules = new HashMap<>();
    private static final Set<UUID> playerAutoRefill = new HashSet<>();
    private static final Map<UUID, Category> playerAutoRefillExclude = new HashMap<>();
    private static final Map<UUID, Map<String, ContOverride>> playerToContOverrides = new HashMap<>();
    private static Map<String, Category> COMPILED_CATS = DEFAULT_CATS;
    private static Ruleset COMPILED_RULES = DEFAULT_RULES;
    private static final Category NO_EXCLUDES = new Category(List.of());
    private static Category COMPILED_AUTOREFILL_EXCLUDE = NO_EXCLUDES;
    public static final Map<String, ContOverride> IMS_CONT_OVERRIDES = new ConcurrentHashMap<>();
    private static Map<String, ContOverride> COMPILED_CONT_OVERRIDES = DEFAULT_CONT_OVERRIDES;
    private static final Map<String, Optional<Pattern>> OVERRIDE_PATTERNS = new ConcurrentHashMap<>();
    private static boolean isDirty = false;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        {
            builder.comment(
                            "Sorting customization",
                            "",
                            "category: categor(y/ies) for sorting",
                            "  name: the name of the category",
                            "  spec: each element denotes a series of semicolon-separated clauses",
                            "  Items need to match all clauses of at least one element",
                            "  Items matching earlier elements are earlier in order",
                            "  A clause of the form /tag:<tag_value> matches a tag",
                            "  Clauses /instanceof:<fully_qualified_name> or /class:<fully_qualified_name> check if item is",
                            "  instance of class or exactly of that class respectively",
                            "  /isFood: matches any food",
                            "  Specifying an item's registry name as a clause checks for that item",
                            "  Prepending an exclamation mark at the start of a clause inverts it",
                            "",
                            "containerOverrides: custom settings per GUI",
                            "  containerClass = screen or menu class name, or a regular expression matching it",
                            "  x = x-position of external sort button relative to GUI top left",
                            "  y = same as above except for the y-position",
                            "  Omit x and y to leave position unchanged",
                            "  sortRange = slots to sort",
                            "  E.g. sortRange = \"5,0-2\" sorts slots 5,0,1,2 in that order",
                            "  sortRange = \"\" disables sorting for that container",
                            "  Built-in entries come back if deleted. To turn one off, keep its containerClass and remove its sortRange line",
                            "  Out-of-bound slots are ignored",
                            "  Omit sortRange to leave as default")
                    .push("sorting");

            CATS =
                    builder
                            .defineList(
                                    "category",
                                    DEFAULT_CATS.entrySet().stream()
                                            .map(ent -> ent.getValue().toConfig(ent.getKey()))
                                            .collect(Collectors.toList()),
                                    obj -> obj instanceof UnmodifiableConfig);

            RULES =
                    builder
                            .comment(
                                    "Rules for sorting",
                                    "Each element is of the form <POS> <CATEGORY>",
                                    "A-D is the row from top to bottom",
                                    "1-9 is the column from left to right",
                                    "POS denotes the target slots",
                                    "Exs. POS = D3 means 3rd slot of hotbar",
                                    "     POS = B means 2nd row, left to right",
                                    "     POS = 9 means 9th column, bottom to top",
                                    "     POS = A1-C9 means slots A1,A2,…,A9,B1,…,B9,C1,…,C9",
                                    "     POS = A9-C1 means slots A9,A8,…,A1,B9,…,B1,C9,…,C1",
                                    "Append v to POS of the form A1-C9 to move in columns instead of rows",
                                    "Append r to POS of the form B or 9 to reverse slot order",
                                    "CATEGORY is the item category to designate the slots to",
                                    "CATEGORY = /LOCKED prevents slots from moving in sorting",
                                    "CATEGORY = /FROZEN has the effect of /LOCKED and, in addition, ignores slot in auto-refill",
                                    "CATEGORY = /OTHER covers all remaining items after other rules are exhausted")
                            .defineList("rules", DEFAULT_RAW_RULES, obj -> obj instanceof String);

            SORT_ORDER =
                    builder
                            .comment(
                                    "Order of items within a category, in /OTHER slots and in containers",
                                    "CREATIVE = creative inventory tab order, then item name",
                                    "NAME = item name",
                                    "MOD = mod, then item name")
                            .defineEnum("sortOrder", SortOrder.CREATIVE);

            CONT_OVERRIDES =
                    builder
                            .defineList(
                                    "containerOverrides",
                                    DEFAULT_CONT_OVERRIDES.entrySet().stream()
                                            .map(ent -> ent.getValue().toConfig(ent.getKey()))
                                            .collect(Collectors.toList()),
                                    obj -> obj instanceof UnmodifiableConfig);

            builder.pop();
        }

        {
            builder.comment("Tweaks").push("tweaks");

            ENABLE_DEBUG = builder.comment("Log the screen and menu class names whenever a GUI opens, for use in containerOverrides").define("enableDebug", false);
            ENABLE_AUTOREFILL = builder.comment("Enable auto-refill").define("autoRefill", true);
            AUTOREFILL_EXCLUDE =
                    builder
                            .comment(
                                    "Items that auto-refill never replaces when they run out",
                                    "Each element uses the same clauses as a category spec element, e.g.",
                                    "\"minecraft:ender_pearl\", \"/tag:c:foods\" or \"/isFood:; !minecraft:golden_carrot\"")
                            .defineListAllowEmpty("autoRefillExclude", List.of(), () -> "", obj -> obj instanceof String);
            ENABLE_QUICKVIEW =
                    builder
                            .comment(
                                    "Enable a quick view of how many items that you're currently holding exists in your inventory by displaying it next your hotbar.")
                            .define("quickView", true);
            ENABLE_SORT =
                    builder
                            .comment(
                                    "0 = disable sorting",
                                    "1 = player sorting only",
                                    "2 = external sorting only",
                                    "3 = all sorting enabled (default)")
                            .defineInRange("enableSort", 3, 0, 3);
            ENABLE_BUTTONS =
                    builder
                            .comment(
                                    "0 = disable buttons (i.e. keybind only)",
                                    "1 = buttons for player sorting only",
                                    "2 = buttons for external sorting only",
                                    "3 = all buttons enabled (default)")
                            .defineInRange("enableButtons", 3, 0, 3);
            ENABLE_QUICK_STACK =
                    builder
                            .comment(
                                    "Show quick stack buttons next to the player and container inventories",
                                    "Clicking moves items into the other inventory, if that inventory already holds the same item",
                                    "Shift-clicking moves everything that fits",
                                    "/LOCKED and /FROZEN slots are left alone")
                            .define("quickStack", true);
            ENABLE_THROW_ALL =
                    builder
                            .comment(
                                    "Ctrl+Shift+drop key over an item throws every stack of that item from the same inventory",
                                    "/LOCKED and /FROZEN slots are left alone, except the stack under the cursor",
                                    "Inactive when Inventory Essentials is installed, which has its own bulk drop on the same keys")
                            .define("throwAll", true);

            builder.pop();
        }

        CLIENT_CONFIG = builder.build();
    }

    private static final Map<String, String> REMOVED_ITEM_CLASSES = Map.of(
            "net.minecraft.world.item.SwordItem", "/tag:minecraft:swords",
            "net.minecraft.world.item.PickaxeItem", "/tag:minecraft:pickaxes");

    public static PacketUpdateConfig getSyncPacket() {
        return new PacketUpdateConfig(
                List.copyOf(CATS.get()),
                List.copyOf(RULES.get()),
                List.copyOf(CONT_OVERRIDES.get()),
                ENABLE_AUTOREFILL.get(),
                List.copyOf(AUTOREFILL_EXCLUDE.get()));
    }

    public static boolean isDirty() {
        return isDirty;
    }

    public static void setDirty(boolean newVal) {
        isDirty = newVal;
        if (isDirty && CLIENT_CONFIG.isLoaded()) {
            migrateRemovedItemClasses();
            COMPILED_CATS = cfgToCompiledCats(CATS.get());
            COMPILED_RULES = new Ruleset(RULES.get());
            COMPILED_AUTOREFILL_EXCLUDE = new Category(AUTOREFILL_EXCLUDE.get());
            Map<String, ContOverride> overrides = cfgToCompiledContOverrides(CONT_OVERRIDES.get());
            IMS_CONT_OVERRIDES.forEach(overrides::putIfAbsent);
            COMPILED_CONT_OVERRIDES = overrides;
        }
    }

    private static void migrateRemovedItemClasses() {
        List<UnmodifiableConfig> migrated = new ArrayList<>();
        boolean changed = false;
        for (UnmodifiableConfig cat : CATS.get()) {
            List<String> spec = cat.getOrElse("spec", List.of());
            List<String> newSpec = spec.stream().map(InvTweaksConfig::migrateSpecElement).toList();
            if (newSpec.equals(spec)) {
                migrated.add(cat);
                continue;
            }
            CommentedConfig copy = CommentedConfig.inMemory();
            copy.set("name", cat.getOrElse("name", ""));
            copy.set("spec", newSpec);
            migrated.add(copy);
            changed = true;
        }
        if (changed) {
            CATS.set(migrated);
            CATS.save();
            InvTweaksMod.LOGGER.info("Replaced category clauses for item classes that no longer exist with item tags");
        }
    }

    private static String migrateSpecElement(String element) {
        String[] clauses = element.split("\\s*;\\s*");
        boolean changed = false;
        for (int i = 0; i < clauses.length; i++) {
            String negation = clauses[i].startsWith("!") ? "!" : "";
            String[] parts = clauses[i].substring(negation.length()).split(":", 2);
            String replacement = parts.length == 2 ? REMOVED_ITEM_CLASSES.get(parts[1]) : null;
            if (replacement != null && (parts[0].equals("/instanceof") || parts[0].equals("/class"))) {
                clauses[i] = negation + replacement;
                changed = true;
            }
        }
        return changed ? String.join("; ", clauses) : element;
    }

    public static void setPlayerCats(Player ent, Map<String, Category> cats) {
        playerToCats.put(ent.getUUID(), cats);
    }

    public static void setPlayerRules(Player ent, Ruleset ruleset) {
        playerToRules.put(ent.getUUID(), ruleset);
    }

    public static void setPlayerAutoRefill(Player ent, boolean autoRefill) {
        if (autoRefill) {
            playerAutoRefill.add(ent.getUUID());
        } else {
            playerAutoRefill.remove(ent.getUUID());
        }
    }

    public static void setPlayerAutoRefillExclude(Player ent, Category exclude) {
        playerAutoRefillExclude.put(ent.getUUID(), exclude);
    }

    public static void setPlayerContOverrides(Player ent, Map<String, ContOverride> val) {
        playerToContOverrides.put(ent.getUUID(), val);
    }

    public static void clearPlayer(Player ent) {
        playerToCats.remove(ent.getUUID());
        playerToRules.remove(ent.getUUID());
        playerAutoRefill.remove(ent.getUUID());
        playerAutoRefillExclude.remove(ent.getUUID());
        playerToContOverrides.remove(ent.getUUID());
    }

    private static boolean usesOwnConfig() {
        return FMLEnvironment.getDist().isClient();
    }

    public static Map<String, Category> getPlayerCats(Player ent) {
        return usesOwnConfig() ? COMPILED_CATS : playerToCats.getOrDefault(ent.getUUID(), DEFAULT_CATS);
    }

    public static Ruleset getPlayerRules(Player ent) {
        return usesOwnConfig() ? COMPILED_RULES : playerToRules.getOrDefault(ent.getUUID(), DEFAULT_RULES);
    }

    public static boolean getPlayerAutoRefill(Player ent) {
        return usesOwnConfig() ? ENABLE_AUTOREFILL.get() : playerAutoRefill.contains(ent.getUUID());
    }

    public static boolean isAutoRefillExcluded(Player ent, ItemStack stack) {
        Category exclude = usesOwnConfig() ? COMPILED_AUTOREFILL_EXCLUDE : playerAutoRefillExclude.getOrDefault(ent.getUUID(), NO_EXCLUDES);
        return exclude.checkStack(stack) >= 0;
    }

    public static @Nullable ContOverride getPlayerContOverride(Player ent, String screenClass, String contClass) {
        Map<String, ContOverride> map = usesOwnConfig() ? COMPILED_CONT_OVERRIDES : playerToContOverrides.getOrDefault(ent.getUUID(), DEFAULT_CONT_OVERRIDES);
        ContOverride exact = map.get(screenClass);
        if (exact == null) {
            exact = map.get(contClass);
        }
        if (exact != null) {
            return exact;
        }
        for (Map.Entry<String, ContOverride> entry : map.entrySet()) {
            Optional<Pattern> pattern = overridePattern(entry.getKey());
            if (pattern.isPresent() && (pattern.get().matcher(screenClass).matches() || pattern.get().matcher(contClass).matches())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private static Optional<Pattern> overridePattern(String key) {
        return OVERRIDE_PATTERNS.computeIfAbsent(key, k -> {
            try {
                return Optional.of(Pattern.compile(k));
            } catch (PatternSyntaxException e) {
                InvTweaksMod.LOGGER.warn("Invalid container override pattern, only the exact class name will match: {}", k);
                return Optional.empty();
            }
        });
    }

    public static boolean isSortEnabled(boolean isPlayerSort) {
        return isFlagEnabled(ENABLE_SORT.get(), isPlayerSort);
    }

    public static boolean isButtonEnabled(boolean isPlayer) {
        return isFlagEnabled(ENABLE_BUTTONS.get(), isPlayer);
    }

    private static boolean isFlagEnabled(int flag, boolean isPlayer) {
        return flag == 3 || flag == (isPlayer ? 1 : 2);
    }

    public static boolean isQuickViewEnabled() {
        return ENABLE_QUICKVIEW.get();
    }

    public static boolean isQuickStackEnabled() {
        return ENABLE_QUICK_STACK.get();
    }

    public static boolean isThrowAllEnabled() {
        return ENABLE_THROW_ALL.get();
    }

    public static SortOrder getSortOrder() {
        return SORT_ORDER.get();
    }

    public static void setSortOrder(SortOrder order) {
        SORT_ORDER.set(order);
    }

    public static void setAutoRefillExclude(List<String> exclude) {
        AUTOREFILL_EXCLUDE.set(exclude);
        setDirty(true);
    }

    public static boolean isDebugEnabled() {
        return CLIENT_CONFIG.isLoaded() && ENABLE_DEBUG.get();
    }

    public static Map<String, Category> cfgToCompiledCats(List<? extends UnmodifiableConfig> configs) {
        Map<String, Category> cats = new LinkedHashMap<>();
        for (UnmodifiableConfig config : configs) {
            String name = config.getOrElse("name", "");
            if (!name.isEmpty() && !name.startsWith("/")) {
                cats.put(name, new Category(config.<List<String>>getOrElse("spec", List.of())));
            }
        }
        return cats;
    }

    public static Map<String, ContOverride> cfgToCompiledContOverrides(List<? extends UnmodifiableConfig> configs) {
        Map<String, ContOverride> overrides = new LinkedHashMap<>();
        for (UnmodifiableConfig config : configs) {
            overrides.put(
                    config.getOrElse("containerClass", ""),
                    new ContOverride(
                            config.getIntOrElse("x", NO_POS_OVERRIDE),
                            config.getIntOrElse("y", NO_POS_OVERRIDE),
                            config.getOrElse("sortRange", NO_SPEC_OVERRIDE)));
        }
        DEFAULT_CONT_OVERRIDES.forEach(overrides::putIfAbsent);
        return overrides;
    }
}
