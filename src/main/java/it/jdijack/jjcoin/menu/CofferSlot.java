package it.jdijack.jjcoin.menu;

import it.jdijack.jjcoin.coffer.CofferStorage;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * One coffer pile in the menu. Vanilla slot logic never moves items in or out of it: CofferMenu handles clicks on
 * these slots itself, because a pile holds more than a stack.
 *
 * <p>The server reports the pile as up to one stack, which syncs the coin kind to the client; the real count goes
 * through a data slot. On the client the slot shows a single coin and CofferScreen draws the real count.
 */
public class CofferSlot extends Slot {
    private static final Container NO_CONTAINER = new SimpleContainer(0);
    private final CofferStorage storage;
    private final int pile;

    public CofferSlot(CofferStorage storage, int pile, int x, int y) {
        super(NO_CONTAINER, pile, x, y);
        this.storage = storage;
        this.pile = pile;
    }

    public int getPile() {
        return pile;
    }

    public int getPileCount() {
        return storage.getCount(pile);
    }

    @Override
    public ItemStack getItem() {
        ItemStack type = storage.getType(pile);
        if (type.isEmpty()) {
            return ItemStack.EMPTY;
        }
        int shown = storage.isClientMirror() ? 1 : Math.min(storage.getCount(pile), type.getMaxStackSize());
        return ItemHandlerHelper.copyStackWithSize(type, shown);
    }

    @Override
    public boolean hasItem() {
        return !storage.isEmpty(pile);
    }

    /** Only sync writes to the slot (client side); on the server it is a no-op. */
    @Override
    public void set(ItemStack stack) {
        if (storage.isClientMirror()) {
            storage.setTypeFromSync(pile, stack);
        }
    }

    @Override
    public void setChanged() {
    }

    @Override
    public ItemStack remove(int amount) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return false;
    }

    @Override
    public boolean mayPickup(Player player) {
        return false;
    }

    @Override
    public int getMaxStackSize() {
        return storage.getCapacity(pile);
    }

    @Override
    public int getMaxStackSize(ItemStack stack) {
        return CofferStorage.capacityFor(stack);
    }
}
