package invtweaks.util;

import java.util.List;
import java.util.Objects;

/**
 * Moves stacks between slots one click at a time, for servers that do not have the mod.
 */
public class SlotArranger {
    private SlotArranger() {
    }

    /** What a slot holds. An empty slot is represented by null. */
    public record Content(Object type, int count) {
    }

    public interface Slots {
        int size();

        /** The current content of a slot, or null if it is empty. */
        Content get(int slot);

        /** The largest stack of its current content that the slot can hold. */
        int limit(int slot);

        /** Whether the slot can take everything that the other slot holds. */
        boolean accepts(int slot, int otherSlot);

        /** Moves as much as possible from one slot onto the same item in another. */
        void merge(int from, int to);

        /** Exchanges two slots. The first is never empty, and is the larger stack if both hold the same item. */
        void swap(int first, int second);
    }

    /** Fills up partial stacks, so that at most one of them is left for each item. */
    public static void consolidate(Slots slots) {
        for (int to = 0; to < slots.size(); to++) {
            for (int from = slots.size() - 1; from > to; from--) {
                Content target = slots.get(to);
                if (target == null || target.count() >= slots.limit(to)) {
                    break;
                }
                Content source = slots.get(from);
                if (source != null && source.type().equals(target.type()) && source.count() < slots.limit(from)) {
                    slots.merge(from, to);
                }
            }
        }
    }

    /** Swaps slots until each holds the wanted content, where null means empty. */
    public static void arrange(Slots slots, List<Content> wanted) {
        for (int slot = 0; slot < slots.size(); slot++) {
            Content want = wanted.get(slot);
            if (want == null || want.equals(slots.get(slot))) {
                continue;
            }
            int source = findSource(slots, wanted, slot);
            if (source < 0) {
                continue;
            }
            Content present = slots.get(slot);
            Content moving = slots.get(source);
            if (!slots.accepts(slot, source) || (present != null && !slots.accepts(source, slot))) {
                continue;
            }
            boolean presentIsLarger = present != null && present.type().equals(moving.type()) && present.count() > moving.count();
            slots.swap(presentIsLarger ? slot : source, presentIsLarger ? source : slot);
        }
    }

    // Slots before the given one are already done, except for those that should end up empty
    private static int findSource(Slots slots, List<Content> wanted, int slot) {
        Content want = wanted.get(slot);
        Content present = slots.get(slot);
        int sameType = -1;
        for (int i = 0; i < slots.size(); i++) {
            Content content = slots.get(i);
            if (i == slot || content == null || (i < slot && wanted.get(i) != null) || content.equals(wanted.get(i))) {
                continue;
            }
            if (content.equals(want)) {
                return i;
            }
            if (sameType < 0 && Objects.equals(content.type(), want.type())) {
                sameType = i;
            }
        }
        return present != null && present.type().equals(want.type()) ? -1 : sameType;
    }
}
