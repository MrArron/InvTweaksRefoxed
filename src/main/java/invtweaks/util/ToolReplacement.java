package invtweaks.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * Picks the stack that takes over from a broken tool.
 */
public class ToolReplacement {
    public static final List<TagKey<Item>> TOOL_TAGS = List.of(ItemTags.SWORDS, ItemTags.PICKAXES, ItemTags.AXES, ItemTags.SHOVELS, ItemTags.HOES, ItemTags.SPEARS);

    private ToolReplacement() {
    }

    public static @Nullable TagKey<Item> toolTag(ItemStack stack) {
        return TOOL_TAGS.stream().filter(stack::is).findFirst().orElse(null);
    }

    /**
     * Prefers the same item with the same enchantments, then the same item, then the same kind of tool with the
     * closest durability. Among equals the most worn one is used up first.
     *
     * @return the chosen slot, or -1 if there is no replacement
     */
    public static int find(ItemStack broken, IntStream slots, IntFunction<ItemStack> items) {
        TagKey<Item> tag = toolTag(broken);
        return slots
                .filter(slot -> {
                    ItemStack candidate = items.apply(slot);
                    return !candidate.isEmpty() && (candidate.is(broken.getItem()) || (tag != null && candidate.is(tag)));
                })
                .boxed()
                .min(Comparator
                        .<Integer>comparingInt(slot -> rank(broken, items.apply(slot)))
                        .thenComparingInt(slot -> Math.abs(items.apply(slot).getMaxDamage() - broken.getMaxDamage()))
                        .thenComparingInt(slot -> items.apply(slot).getMaxDamage() - items.apply(slot).getDamageValue()))
                .orElse(-1);
    }

    private static int rank(ItemStack broken, ItemStack candidate) {
        if (!candidate.is(broken.getItem())) {
            return 2;
        }
        return Objects.equals(candidate.get(DataComponents.ENCHANTMENTS), broken.get(DataComponents.ENCHANTMENTS)) ? 0 : 1;
    }
}
