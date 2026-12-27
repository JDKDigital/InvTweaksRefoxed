package invtweaks.test;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

import org.jspecify.annotations.Nullable;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

@EventBusSubscriber(modid = InvTweaksTestMod.MODID)
public final class TestCommands {
    private static final boolean ENABLED = Boolean.getBoolean("ittest.server");
    private static final Path RESULTS = FMLPaths.GAMEDIR.get().resolve("ittest-results.txt");
    private static final Map<String, Scenario> SCENARIOS = new LinkedHashMap<>();

    private static int passed;
    private static int failed;
    private static BlockPos chestPos = BlockPos.ZERO;
    private static StickyContainer sticky;

    private interface Setup {
        void run(ServerPlayer player);
    }

    private interface Verify {
        @Nullable
        String run(ServerPlayer player);
    }

    private record Scenario(Setup setup, Verify verify) {
    }

    static {
        SCENARIOS.put("sort_name", new Scenario(
                player -> openChest(player, false),
                player -> expectChest(player, List.of("minecraft:apple x8", "minecraft:bread x1", "minecraft:diamond x2", "minecraft:oak_planks x4", "minecraft:stone x1"))));
        if (hasModdedItems()) {
            SCENARIOS.put("sort_mod", new Scenario(
                    player -> openChest(player, true),
                    player -> expectChest(player, List.of("laserio:laser_node x1", "minecraft:apple x8", "minecraft:bread x1", "minecraft:diamond x2", "minecraft:oak_planks x4", "minecraft:stone x1", "refinedstorage:silicon x1"))));
        }
        SCENARIOS.put("sort_creative", new Scenario(
                player -> openChest(player, false),
                player -> expectChest(player, List.of("minecraft:oak_planks x4", "minecraft:stone x1", "minecraft:apple x8", "minecraft:bread x1", "minecraft:diamond x2"))));
        SCENARIOS.put("guard", new Scenario(TestCommands::openSticky, player -> {
            List<String> actual = slots(sticky);
            List<String> expected = List.of("0 minecraft:diamond x5", "5 minecraft:apple x3");
            return actual.equals(expected) ? null : "expected " + expected + " but found " + actual;
        }));
        SCENARIOS.put("quick_stack", new Scenario(TestCommands::setupQuickStack, TestCommands::verifyQuickStack));
        SCENARIOS.put("laserio_player_sort", new Scenario(TestCommands::setupLaserNode, player -> {
            List<String> actual = slots(player.getInventory(), 0, Inventory.INVENTORY_SIZE);
            List<String> expected = List.of("9 minecraft:apple x3", "10 minecraft:diamond x2");
            return actual.equals(expected) ? null : "expected " + expected + " but found " + actual;
        }));
        SCENARIOS.put("throw_all", new Scenario(TestCommands::setupThrowAll, TestCommands::verifyThrowAll));
        SCENARIOS.put("refill", new Scenario(TestCommands::setupRefill, player -> verifyRefill(player, true)));
        SCENARIOS.put("refill_exclude", new Scenario(TestCommands::setupRefill, player -> verifyRefill(player, false)));
    }

    public static boolean hasModdedItems() {
        return hasLaserIO() && ModList.get().isLoaded("refinedstorage");
    }

    public static boolean hasLaserIO() {
        return ModList.get().isLoaded("laserio");
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        if (!ENABLED) {
            return;
        }
        event.getDispatcher().register(Commands.literal("ittest")
                .then(Commands.literal("prepare").executes(TestCommands::prepare))
                .then(Commands.literal("setup")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(context -> runScenario(context, true))))
                .then(Commands.literal("verify")
                        .then(Commands.argument("name", StringArgumentType.word()).executes(context -> runScenario(context, false))))
                .then(Commands.literal("client")
                        .then(Commands.argument("name", StringArgumentType.word())
                                .then(Commands.argument("outcome", StringArgumentType.word())
                                        .then(Commands.argument("detail", StringArgumentType.greedyString()).executes(TestCommands::clientResult)))))
                .then(Commands.literal("summary").executes(context -> {
                    write("ITTEST SUMMARY passed=" + passed + " failed=" + failed);
                    return 1;
                }))
                .then(Commands.literal("stop").executes(context -> {
                    context.getSource().getServer().halt(false);
                    return 1;
                })));
    }

    private static int prepare(CommandContext<CommandSourceStack> context) {
        passed = 0;
        failed = 0;
        try {
            Files.deleteIfExists(RESULTS);
        } catch (IOException e) {
            InvTweaksTestMod.LOGGER.error("ITTEST could not clear {}", RESULTS, e);
        }
        return 1;
    }

    private static int runScenario(CommandContext<CommandSourceStack> context, boolean setup) {
        String name = StringArgumentType.getString(context, "name");
        Scenario scenario = SCENARIOS.get(name);
        if (scenario == null) {
            record(name, "unknown scenario");
            return 0;
        }
        try {
            ServerPlayer player = context.getSource().getPlayerOrException();
            if (setup) {
                scenario.setup().run(player);
            } else {
                record(name, scenario.verify().run(player));
            }
        } catch (Exception e) {
            record(name, (setup ? "setup failed: " : "verify failed: ") + e);
        }
        return 1;
    }

    private static int clientResult(CommandContext<CommandSourceStack> context) {
        String name = StringArgumentType.getString(context, "name");
        String outcome = StringArgumentType.getString(context, "outcome");
        String detail = StringArgumentType.getString(context, "detail");
        switch (outcome) {
            case "pass" -> {
                passed++;
                write("PASS " + name + ": " + detail);
            }
            case "info" -> write("INFO " + name + ": " + detail);
            default -> record(name, detail);
        }
        return 1;
    }

    private static void record(String name, @Nullable String failure) {
        if (failure == null) {
            passed++;
            write("PASS " + name);
        } else {
            failed++;
            write("FAIL " + name + ": " + failure);
        }
    }

    private static void write(String line) {
        InvTweaksTestMod.LOGGER.info("ITTEST {}", line);
        try {
            Files.writeString(RESULTS, line + System.lineSeparator(), StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            InvTweaksTestMod.LOGGER.error("ITTEST could not write {}", RESULTS, e);
        }
    }

    private static void reset(ServerPlayer player) {
        player.closeContainer();
        player.getInventory().clearContent();
        player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16)).forEach(Entity::discard);
    }

    private static ItemStack stack(String id, int count) {
        Item item = BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
        if (item == Items.AIR) {
            throw new IllegalStateException("unknown item " + id);
        }
        return new ItemStack(item, count);
    }

    private static ChestBlockEntity placeChest(ServerPlayer player) {
        ServerLevel level = player.level();
        chestPos = player.blockPosition().offset(2, 0, 0);
        level.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(chestPos) instanceof ChestBlockEntity chest)) {
            throw new IllegalStateException("no chest at " + chestPos);
        }
        chest.clearContent();
        return chest;
    }

    private static void openChest(ServerPlayer player, boolean modded) {
        reset(player);
        ChestBlockEntity chest = placeChest(player);
        chest.setItem(3, stack("minecraft:stone", 1));
        chest.setItem(7, stack("minecraft:apple", 3));
        chest.setItem(10, stack("minecraft:diamond", 2));
        chest.setItem(15, stack("minecraft:oak_planks", 4));
        chest.setItem(20, stack("minecraft:bread", 1));
        chest.setItem(22, stack("minecraft:apple", 5));
        if (modded) {
            chest.setItem(1, stack("laserio:laser_node", 1));
            chest.setItem(12, stack("refinedstorage:silicon", 1));
        }
        player.openMenu(chest);
    }

    @Nullable
    private static String expectChest(ServerPlayer player, List<String> expected) {
        if (!(player.level().getBlockEntity(chestPos) instanceof ChestBlockEntity chest)) {
            return "chest is gone";
        }
        List<String> actual = contents(chest);
        return actual.equals(expected) ? null : "expected " + expected + " but found " + actual;
    }

    private static void openSticky(ServerPlayer player) {
        reset(player);
        sticky = new StickyContainer();
        sticky.fill(0, stack("minecraft:diamond", 5));
        sticky.fill(5, stack("minecraft:apple", 3));
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> ChestMenu.threeRows(id, inventory, sticky), Component.literal("Sticky")));
    }

    private static void setupQuickStack(ServerPlayer player) {
        reset(player);
        ChestBlockEntity chest = placeChest(player);
        chest.setItem(0, stack("minecraft:diamond", 1));
        Inventory inventory = player.getInventory();
        inventory.setItem(0, stack("minecraft:diamond", 3));
        inventory.setItem(9, stack("minecraft:diamond", 10));
        inventory.setItem(10, stack("minecraft:apple", 5));
        player.openMenu(chest);
    }

    @Nullable
    private static String verifyQuickStack(ServerPlayer player) {
        if (!(player.level().getBlockEntity(chestPos) instanceof ChestBlockEntity chest)) {
            return "chest is gone";
        }
        List<String> chestContents = slots(chest);
        List<String> inventory = slots(player.getInventory(), 0, Inventory.INVENTORY_SIZE);
        List<String> expectedChest = List.of("0 minecraft:diamond x11");
        List<String> expectedInventory = List.of("0 minecraft:diamond x3", "10 minecraft:apple x5");
        if (!chestContents.equals(expectedChest)) {
            return "chest expected " + expectedChest + " but found " + chestContents;
        }
        return inventory.equals(expectedInventory) ? null : "inventory expected " + expectedInventory + " but found " + inventory;
    }

    private static void setupLaserNode(ServerPlayer player) {
        reset(player);
        ServerLevel level = player.level();
        BlockPos pos = player.blockPosition().offset(-2, 0, 0);
        Block block = BuiltInRegistries.BLOCK.getValue(Identifier.parse("laserio:laser_node"));
        if (block == Blocks.AIR) {
            throw new IllegalStateException("Laser IO is not loaded");
        }
        level.setBlock(pos, block.defaultBlockState(), Block.UPDATE_ALL);
        player.getInventory().setItem(9, stack("minecraft:diamond", 2));
        player.getInventory().setItem(20, stack("minecraft:apple", 3));
        player.connection.send(new ClientboundBlockUpdatePacket(level, pos));
        if (level.getBlockEntity(pos) instanceof BlockEntity blockEntity && blockEntity.getUpdatePacket() instanceof Packet<?> update) {
            player.connection.send(update);
        }
        level.getBlockState(pos).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        if (player.containerMenu == player.inventoryMenu) {
            throw new IllegalStateException("the Laser Node menu did not open");
        }
    }

    private static void setupThrowAll(ServerPlayer player) {
        reset(player);
        Inventory inventory = player.getInventory();
        inventory.setItem(0, stack("minecraft:diamond", 5));
        inventory.setItem(9, stack("minecraft:diamond", 10));
        inventory.setItem(12, stack("minecraft:apple", 4));
        inventory.setItem(15, stack("minecraft:diamond", 20));
    }

    @Nullable
    private static String verifyThrowAll(ServerPlayer player) {
        List<String> inventory = slots(player.getInventory(), 0, Inventory.INVENTORY_SIZE);
        List<String> expected = List.of("0 minecraft:diamond x5", "12 minecraft:apple x4");
        if (!inventory.equals(expected)) {
            return "inventory expected " + expected + " but found " + inventory;
        }
        int dropped = player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(16)).stream()
                .map(ItemEntity::getItem)
                .filter(stack -> stack.is(Items.DIAMOND))
                .mapToInt(ItemStack::getCount)
                .sum();
        return dropped == 30 ? null : "expected 30 dropped diamonds but found " + dropped;
    }

    private static void setupRefill(ServerPlayer player) {
        reset(player);
        Inventory inventory = player.getInventory();
        inventory.setSelectedSlot(0);
        player.connection.send(new ClientboundSetHeldSlotPacket(0));
        inventory.setItem(0, stack("minecraft:snowball", 1));
        inventory.setItem(20, stack("minecraft:snowball", 5));
    }

    @Nullable
    private static String verifyRefill(ServerPlayer player, boolean refilled) {
        List<String> inventory = slots(player.getInventory(), 0, Inventory.INVENTORY_SIZE);
        List<String> expected = refilled ? List.of("0 minecraft:snowball x5") : List.of("20 minecraft:snowball x5");
        return inventory.equals(expected) ? null : "inventory expected " + expected + " but found " + inventory;
    }

    private static String key(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()) + " x" + stack.getCount();
    }

    private static List<String> slots(Container container) {
        return slots(container, 0, container.getContainerSize());
    }

    private static List<String> slots(Container container, int from, int to) {
        List<String> result = new ArrayList<>();
        for (int i = from; i < to; i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                result.add(i + " " + key(stack));
            }
        }
        return result;
    }

    private static List<String> contents(Container container) {
        return IntStream.range(0, container.getContainerSize())
                .mapToObj(container::getItem)
                .filter(stack -> !stack.isEmpty())
                .map(TestCommands::key)
                .toList();
    }

    private static final class StickyContainer extends SimpleContainer {
        private boolean filled;

        private StickyContainer() {
            super(27);
        }

        private void fill(int slot, ItemStack stack) {
            super.setItem(slot, stack);
            filled = true;
        }

        @Override
        public void setItem(int slot, ItemStack stack) {
            if (slot == 0 && filled) {
                return;
            }
            super.setItem(slot, stack);
        }
    }

    private TestCommands() {
    }
}
