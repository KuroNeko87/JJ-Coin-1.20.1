package it.jdijack.jjcoin.coffer;

import it.jdijack.jjcoin.ModRegistry;
import it.jdijack.jjcoin.item.CoinItem;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The coffer's 27 piles. Each pile holds one kind of coin, up to 10 full stacks (500 coins at the default stack
 * size of 50). Replaces the 1.12.2 ExtendedItemStack / ExtendedItemStackHandler pair, which kept a list of 10
 * ItemStacks per slot; here a pile is one item and a count.
 *
 * <p>On the client, a menu uses a mirror storage that is filled by slot and data sync instead of by NBT.
 */
public class CofferStorage {
    public static final int SIZE = 27;
    public static final int STACKS_PER_PILE = 10;

    private final ItemStack[] types = new ItemStack[SIZE];
    private final int[] counts = new int[SIZE];
    private final Runnable onChange;
    private final boolean clientMirror;

    public CofferStorage(Runnable onChange) {
        this(onChange, false);
    }

    private CofferStorage(Runnable onChange, boolean clientMirror) {
        this.onChange = onChange;
        this.clientMirror = clientMirror;
        Arrays.fill(types, ItemStack.EMPTY);
    }

    public static CofferStorage clientMirror() {
        return new CofferStorage(() -> {
        }, true);
    }

    public boolean isClientMirror() {
        return clientMirror;
    }

    public boolean isEmpty(int pile) {
        return counts[pile] <= 0 || types[pile].isEmpty();
    }

    /** The coin kind in this pile (count 1), or EMPTY. */
    public ItemStack getType(int pile) {
        return isEmpty(pile) ? ItemStack.EMPTY : types[pile];
    }

    public int getCount(int pile) {
        return isEmpty(pile) ? 0 : counts[pile];
    }

    public static int capacityFor(ItemStack stack) {
        return stack.getMaxStackSize() * STACKS_PER_PILE;
    }

    public int getCapacity(int pile) {
        return isEmpty(pile) ? 64 * STACKS_PER_PILE : capacityFor(types[pile]);
    }

    public boolean canAccept(int pile, ItemStack stack) {
        if (stack.isEmpty() || !CoinItem.isCoin(stack)) {
            return false;
        }
        return isEmpty(pile) || ItemStack.isSameItemSameTags(types[pile], stack);
    }

    /** Puts as much of {@code stack} as fits into the pile and returns the rest (the stack itself if nothing fit). */
    public ItemStack insert(int pile, ItemStack stack, boolean simulate) {
        if (!canAccept(pile, stack)) {
            return stack;
        }
        int space = capacityFor(stack) - getCount(pile);
        int moved = Math.min(space, stack.getCount());
        if (moved <= 0) {
            return stack;
        }
        if (!simulate) {
            if (isEmpty(pile)) {
                types[pile] = ItemHandlerHelper.copyStackWithSize(stack, 1);
                counts[pile] = 0;
            }
            counts[pile] += moved;
            onChange.run();
        }
        return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - moved);
    }

    /** Takes up to {@code amount} coins (any amount, not limited to one stack). */
    public ItemStack extract(int pile, int amount, boolean simulate) {
        if (amount <= 0 || isEmpty(pile)) {
            return ItemStack.EMPTY;
        }
        int taken = Math.min(amount, counts[pile]);
        ItemStack out = ItemHandlerHelper.copyStackWithSize(types[pile], taken);
        if (!simulate) {
            counts[pile] -= taken;
            if (counts[pile] <= 0) {
                types[pile] = ItemStack.EMPTY;
                counts[pile] = 0;
            }
            onChange.run();
        }
        return out;
    }

    /** Total value of all coins, in copper. */
    public long totalValue() {
        long total = 0;
        for (int i = 0; i < SIZE; i++) {
            total += (long) CoinItem.unitValue(getType(i)) * getCount(i);
        }
        return total;
    }

    /**
     * Replaces the contents with the fewest coins worth {@code total} (diamond first), as the 1.12.2
     * aggiungiMonete / sottraiMonete did. Returns false and changes nothing if that would not fit.
     */
    public boolean rebalance(long total) {
        if (total < 0) {
            return false;
        }
        List<CoinItem> coins = ModRegistry.coinsByValueDescending();
        long[] amounts = new long[coins.size()];
        long rest = total;
        long pilesNeeded = 0;
        for (int c = 0; c < coins.size(); c++) {
            int value = coins.get(c).getValue();
            amounts[c] = rest / value;
            rest %= value;
            int capacity = capacityFor(new ItemStack(coins.get(c)));
            pilesNeeded += (amounts[c] + capacity - 1) / capacity;
        }
        if (rest != 0 || pilesNeeded > SIZE) {
            return false;
        }
        Arrays.fill(types, ItemStack.EMPTY);
        Arrays.fill(counts, 0);
        int pile = 0;
        for (int c = 0; c < coins.size(); c++) {
            ItemStack type = new ItemStack(coins.get(c));
            int capacity = capacityFor(type);
            long left = amounts[c];
            while (left > 0) {
                int n = (int) Math.min(left, capacity);
                types[pile] = type.copy();
                counts[pile] = n;
                left -= n;
                pile++;
            }
        }
        onChange.run();
        return true;
    }

    /** Empties the storage and returns its contents as normal-sized stacks (for dropping). */
    public List<ItemStack> drain() {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < SIZE; i++) {
            while (!isEmpty(i)) {
                out.add(extract(i, types[i].getMaxStackSize(), false));
            }
        }
        return out;
    }

    // ---- client sync ----

    public void setTypeFromSync(int pile, ItemStack stack) {
        types[pile] = stack.isEmpty() ? ItemStack.EMPTY : ItemHandlerHelper.copyStackWithSize(stack, 1);
    }

    public void setCountFromSync(int pile, int count) {
        counts[pile] = Math.max(0, count);
    }

    // ---- saving ----

    public ListTag save() {
        ListTag list = new ListTag();
        for (int i = 0; i < SIZE; i++) {
            if (!isEmpty(i)) {
                CompoundTag tag = new CompoundTag();
                tag.putByte("Slot", (byte) i);
                tag.put("Item", types[i].save(new CompoundTag()));
                tag.putInt("Count", counts[i]);
                list.add(tag);
            }
        }
        return list;
    }

    public void load(ListTag list) {
        Arrays.fill(types, ItemStack.EMPTY);
        Arrays.fill(counts, 0);
        for (int n = 0; n < list.size(); n++) {
            CompoundTag tag = list.getCompound(n);
            int slot = tag.getByte("Slot") & 255;
            ItemStack type = ItemStack.of(tag.getCompound("Item"));
            int count = tag.getInt("Count");
            if (slot < SIZE && !type.isEmpty() && count > 0) {
                types[slot] = ItemHandlerHelper.copyStackWithSize(type, 1);
                counts[slot] = count;
            }
        }
    }
}
