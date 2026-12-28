package invtweaks.util;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

/**
 * How sorted stacks are laid out in a container. The order matters: repeated sorting cycles through the values.
 */
public enum SortLayout {
    /** Packed from the first slot onwards. */
    DEFAULT,
    /** Every item type gets its own column section. */
    COLUMNS,
    /** Every item type gets its own row section. */
    ROWS;

    public SortLayout next() {
        return values()[(ordinal() + 1) % values().length];
    }

    /**
     * Assigns slots of a grid to groups of stacks, one group per item type.
     *
     * @param groupSizes number of stacks in each group, in sorted order
     * @return for each group the row-major slot indices to fill, in order
     */
    public List<int[]> arrange(int rows, int cols, int[] groupSizes) {
        if (Arrays.stream(groupSizes).sum() > rows * cols) {
            throw new IllegalArgumentException("Too many stacks for a " + rows + "x" + cols + " grid");
        }
        boolean columns = this == COLUMNS;
        int lines = columns ? cols : rows;
        int length = columns ? rows : cols;

        int[][] positions = this == DEFAULT ? null : sections(lines, length, groupSizes);
        if (positions == null) {
            positions = packed(groupSizes);
        }
        List<int[]> result = new ArrayList<>();
        for (int[] group : positions) {
            result.add(Arrays.stream(group)
                    .map(pos -> columns ? (pos % length) * cols + pos / length : pos)
                    .toArray());
        }
        return result;
    }

    private static int[][] packed(int[] groupSizes) {
        int[][] result = new int[groupSizes.length][];
        int next = 0;
        for (int i = 0; i < groupSizes.length; i++) {
            result[i] = IntStream.range(next, next + groupSizes[i]).toArray();
            next += groupSizes[i];
        }
        return result;
    }

    // Tries the widest sections first. Placing large groups first can fit where the sorted order does not.
    private static int[][] sections(int lines, int length, int[] groupSizes) {
        List<Integer> sorted = IntStream.range(0, groupSizes.length).boxed().toList();
        List<Integer> largestFirst = new ArrayList<>(sorted);
        largestFirst.sort(Comparator.comparing((Integer group) -> groupSizes[group], Collections.reverseOrder()));
        for (int perLine = 1; perLine <= length; perLine++) {
            int width = length / perLine;
            if (perLine > 1 && width == length / (perLine - 1)) {
                continue;
            }
            for (List<Integer> order : List.of(sorted, largestFirst)) {
                int[][] result = place(lines, length, width, groupSizes, order);
                if (result != null) {
                    return result;
                }
            }
        }
        return null;
    }

    private static int[][] place(int lines, int length, int width, int[] groupSizes, List<Integer> order) {
        int[][] result = new int[groupSizes.length][];
        int usable = length / width * width;
        int line = 0;
        int offset = 0;
        for (int group : order) {
            int size = groupSizes[group];
            int needed = (size + width - 1) / width * width;
            // The end of a line that is too short for another section belongs to its last section
            boolean fits = offset < usable && size <= length - offset;
            if (offset > 0 && !fits) {
                line++;
                offset = 0;
            }
            int start = line * length + offset;
            if (start + size > lines * length) {
                return null;
            }
            result[group] = IntStream.range(start, start + size).toArray();
            if (size > length) {
                line += (size + length - 1) / length;
                offset = 0;
            } else {
                offset += needed;
            }
        }
        return result;
    }
}
