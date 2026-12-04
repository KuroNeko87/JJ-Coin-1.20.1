package it.jdijack.jjcoin.coffer;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * What hoppers and pipes see on the coffer's top and sides: coins can go in, nothing comes out.
 * (1.12.2 exposed its full handler on those faces, so other mods could also pull coins out of someone's coffer.)
 */
public class CofferInsertHandler implements IItemHandler {
    private final CofferStorage storage;

    public CofferInsertHandler(CofferStorage storage) {
        this.storage = storage;
    }

    @Override
    public int getSlots() {
        return CofferStorage.SIZE;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        ItemStack type = storage.getType(slot);
        return type.isEmpty() ? ItemStack.EMPTY
                : ItemHandlerHelper.copyStackWithSize(type, Math.min(storage.getCount(slot), type.getMaxStackSize()));
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return storage.insert(slot, stack, simulate);
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        return ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return storage.getCapacity(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return storage.canAccept(slot, stack);
    }
}
