package invtweaks.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import invtweaks.InvTweaksMod;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

import java.util.*;
import java.util.function.Predicate;
import java.util.stream.IntStream;

public class Category {
    private final List<String> spec;
    private final List<List<Predicate<ItemStack>>> compiledSpec = new ArrayList<>();

    public Category(List<? extends String> spec) {
        this.spec = List.copyOf(spec);
        for (String subspec : spec) {
            List<Predicate<ItemStack>> compiledSubspec = new ArrayList<>();
            for (String clause : subspec.split("\\s*;\\s*")) {
                compiledSubspec.add(compileClause(clause).orElse(stack -> false));
            }
            compiledSpec.add(compiledSubspec);
        }
    }

    public Category(String... spec) {
        this(Arrays.asList(spec));
    }

    private static Optional<Predicate<ItemStack>> compileClause(String clause) {
        if (clause.startsWith("!")) {
            return compileClause(clause.substring(1)).map(Predicate::negate);
        }

        String[] parts = clause.split(":", 2);
        String argument = parts.length > 1 ? parts[1] : "";
        if (parts[0].equals("/tag")) {
            Identifier tagId = Identifier.tryParse(argument);
            if (tagId == null) {
                InvTweaksMod.LOGGER.warn("Invalid tag id, the spec element containing it matches nothing: {}", clause);
                return Optional.empty();
            }
            TagKey<Item> itemKey = TagKey.create(BuiltInRegistries.ITEM.key(), tagId);
            TagKey<Block> blockKey = TagKey.create(BuiltInRegistries.BLOCK.key(), tagId);

            return Optional.of(stack -> stack.is(itemKey) || (
                    stack.getItem() instanceof BlockItem blockItem
                            && blockItem.getBlock().defaultBlockState().is(blockKey))
            );
        } else if (parts[0].equals("/instanceof") || parts[0].equals("/class")) {
            try {
                Class<?> clazz = Class.forName(argument);
                if (parts[0].equals("/instanceof")) {
                    return Optional.of(st -> clazz.isInstance(st.getItem()));
                } else {
                    return Optional.of(st -> st.getItem().getClass().equals(clazz));
                }
            } catch (ClassNotFoundException | LinkageError e) {
                InvTweaksMod.LOGGER.warn("Class not found, the spec element containing it matches nothing: {}", clause);
                return Optional.empty();
            }
        } else if (parts[0].equals("/isFood")) {
            return Optional.of(stack -> stack.has(DataComponents.FOOD));
        } else {
            Identifier itemId = Identifier.tryParse(clause);
            if (itemId == null) {
                InvTweaksMod.LOGGER.warn("Invalid item id, the spec element containing it matches nothing: {}", clause);
                return Optional.empty();
            }
            return Optional.of(st -> itemId.equals(BuiltInRegistries.ITEM.getKey(st.getItem())));
        }
    }

    public int checkStack(ItemStack stack) {
        return IntStream.range(0, compiledSpec.size())
                .filter(idx -> compiledSpec.get(idx).stream().allMatch(pr -> pr.test(stack)))
                .findFirst()
                .orElse(-1);
    }

    public CommentedConfig toConfig(String catName) {
        CommentedConfig result = CommentedConfig.inMemory();
        result.set("name", catName);
        result.set("spec", spec);
        return result;
    }
}