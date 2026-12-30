package invtweaks.util;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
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
     * Only takes tools with exactly the same enchantments, or else unenchanted ones, so that a tool enchanted for
     * another purpose is never used up by accident. Within each group the same item comes before other tools of the
     * same kind, then the closest durability, then the most worn one.
     *
     * @return the chosen slot, or -1 if there is no replacement
     */
    public static int find(ItemStack broken, IntStream slots, IntFunction<ItemStack> items) {
        TagKey<Item> tag = toolTag(broken);
        return slots
                .filter(slot -> {
                    ItemStack candidate = items.apply(slot);
                    return !candidate.isEmpty()
                            && (candidate.is(broken.getItem()) || (tag != null && candidate.is(tag)))
                            && (hasSameEnchantments(broken, candidate) || enchantments(candidate).isEmpty());
                })
                .boxed()
                .min(Comparator
                        .<Integer>comparingInt(slot -> hasSameEnchantments(broken, items.apply(slot)) ? 0 : 1)
                        .thenComparingInt(slot -> items.apply(slot).is(broken.getItem()) ? 0 : 1)
                        .thenComparingInt(slot -> Math.abs(items.apply(slot).getMaxDamage() - broken.getMaxDamage()))
                        .thenComparingInt(slot -> items.apply(slot).getMaxDamage() - items.apply(slot).getDamageValue()))
                .orElse(-1);
    }

    private static boolean hasSameEnchantments(ItemStack broken, ItemStack candidate) {
        return enchantments(broken).equals(enchantments(candidate));
    }

    private static ItemEnchantments enchantments(ItemStack stack) {
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
    }
}
