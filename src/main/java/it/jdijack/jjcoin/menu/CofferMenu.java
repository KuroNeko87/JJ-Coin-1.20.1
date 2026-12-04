package it.jdijack.jjcoin.menu;

import it.jdijack.jjcoin.ModRegistry;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import it.jdijack.jjcoin.coffer.CofferStorage;
import it.jdijack.jjcoin.item.CoinItem;
import it.jdijack.jjcoin.item.CoinPurseItem;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemHandlerHelper;

/**
 * The coffer screen: 27 piles of up to 500 coins, then the player's inventory.
 *
 * <p>Clicks on piles (1.12.2 ContainerCoffer.slotClick): left click with an empty hand takes a stack, right click
 * half a stack; left click with coins puts them all in, right click one; shift-click moves the pile to the inventory
 * as far as it fits. Shift-clicking coins in the inventory fills matching piles, then empty ones. Number-key swaps
 * and dragging do nothing on piles. Middle click in creative takes a full stack (a copy), Q drops one or (Ctrl) a stack.
 */
public class CofferMenu extends AbstractContainerMenu {
    private static final int PILES = CofferStorage.SIZE;
    private static final int INVENTORY_START = PILES;
    private static final int INVENTORY_END = PILES + 36;

    @Nullable
    private final CofferBlockEntity blockEntity;
    private final Player player;
    private final CofferStorage storage;
    private final ContainerLevelAccess access;
    /** Opened with a coin purse: no distance limit, no lid animation, and the coffer's chunk is kept loaded. */
    private boolean remote;

    /** Server side, opened at the coffer. */
    public CofferMenu(int containerId, Inventory inventory, CofferBlockEntity blockEntity) {
        this(containerId, inventory, blockEntity, false);
    }

    /** Server side; {@code remote} when opened with a coin purse. */
    public CofferMenu(int containerId, Inventory inventory, CofferBlockEntity blockEntity, boolean remote) {
        this(containerId, inventory, blockEntity, blockEntity.getStorage(),
                ContainerLevelAccess.create(blockEntity.getLevel(), blockEntity.getBlockPos()));
        this.remote = remote;
        if (remote) {
            CoinPurseItem.keepLoaded(blockEntity);
        } else {
            blockEntity.startOpen(inventory.player);
        }
    }

    /** Client side. */
    public static CofferMenu fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf buf) {
        buf.readBlockPos();
        return new CofferMenu(containerId, inventory, null, CofferStorage.clientMirror(), ContainerLevelAccess.NULL);
    }

    private CofferMenu(int containerId, Inventory inventory, @Nullable CofferBlockEntity blockEntity, CofferStorage storage,
                       ContainerLevelAccess access) {
        super(ModRegistry.COFFER_MENU.get(), containerId);
        this.blockEntity = blockEntity;
        this.player = inventory.player;
        this.storage = storage;
        this.access = access;

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new CofferSlot(storage, col + row * 9, 8 + col * 18, 18 + row * 18));
            }
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }

        // Real pile sizes (values are sent as shorts; a pile holds at most 640 even with 64-stacking coins)
        addDataSlots(new ContainerData() {
            @Override
            public int get(int index) {
                return storage.getCount(index);
            }

            @Override
            public void set(int index, int value) {
                storage.setCountFromSync(index, value);
            }

            @Override
            public int getCount() {
                return PILES;
            }
        });
    }

    @Nullable
    public CofferBlockEntity getBlockEntity() {
        return blockEntity;
    }

    public long getTotalValue() {
        return storage.totalValue();
    }

    @Override
    public boolean stillValid(Player player) {
        if (blockEntity == null) {
            return true;
        }
        if (blockEntity.isRemoved()) {
            return false;
        }
        if (remote) {
            return blockEntity.isOwner(player) && CoinPurseItem.hasPurse(player)
                    && CoinPurseItem.reachProblem(player, blockEntity) == null;
        }
        return stillValid(access, player, ModRegistry.COFFER.get());
    }

    @Override
    public void broadcastChanges() {
        if (remote && blockEntity != null) {
            CoinPurseItem.keepLoaded(blockEntity);
        }
        // A raider looting through the screen keeps the owner's purse locked
        if (blockEntity != null && !remote && blockEntity.isRaider(player)) {
            blockEntity.noteRaidActivity(player);
        }
        super.broadcastChanges();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (blockEntity != null && !remote) {
            blockEntity.stopOpen(player);
        }
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < PILES) {
            clickPile(slotId, button, clickType, player);
        } else {
            super.clicked(slotId, button, clickType, player);
        }
    }

    private void clickPile(int pile, int button, ClickType clickType, Player player) {
        ItemStack carried = getCarried();
        switch (clickType) {
            case PICKUP -> {
                if (carried.isEmpty()) {
                    if (storage.isEmpty(pile)) {
                        return;
                    }
                    int amount = Math.min(storage.getCount(pile), storage.getType(pile).getMaxStackSize());
                    if (button == 1) {
                        amount = (amount + 1) / 2;
                    }
                    setCarried(storage.extract(pile, amount, false));
                } else if (storage.canAccept(pile, carried)) {
                    ItemStack offered = button == 1 ? ItemHandlerHelper.copyStackWithSize(carried, 1) : carried;
                    ItemStack rest = storage.insert(pile, offered, false);
                    carried.shrink(offered.getCount() - rest.getCount());
                    setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
                }
            }
            case QUICK_MOVE -> {
                while (!storage.isEmpty(pile)) {
                    ItemStack type = storage.getType(pile);
                    int amount = Math.min(storage.getCount(pile), type.getMaxStackSize());
                    ItemStack moving = ItemHandlerHelper.copyStackWithSize(type, amount);
                    moveItemStackTo(moving, INVENTORY_START, INVENTORY_END, true);
                    int moved = amount - moving.getCount();
                    if (moved <= 0) {
                        break;
                    }
                    storage.extract(pile, moved, false);
                }
            }
            case CLONE -> {
                if (player.getAbilities().instabuild && carried.isEmpty() && !storage.isEmpty(pile)) {
                    ItemStack type = storage.getType(pile);
                    setCarried(ItemHandlerHelper.copyStackWithSize(type, type.getMaxStackSize()));
                }
            }
            case THROW -> {
                if (carried.isEmpty() && !storage.isEmpty(pile)) {
                    int amount = button == 0 ? 1 : Math.min(storage.getCount(pile), storage.getType(pile).getMaxStackSize());
                    player.drop(storage.extract(pile, amount, false), true);
                }
            }
            default -> {
                // SWAP, QUICK_CRAFT (drag) and PICKUP_ALL do nothing on piles
            }
        }
    }

    /** Shift-click from the player's inventory (pile slots are handled in {@link #clickPile}). */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < INVENTORY_START || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty() || !CoinItem.isCoin(stack)) {
            return ItemStack.EMPTY;
        }
        ItemStack rest = stack.copy();
        for (int pile = 0; pile < PILES && !rest.isEmpty(); pile++) {
            if (!storage.isEmpty(pile)) {
                rest = storage.insert(pile, rest, false);
            }
        }
        for (int pile = 0; pile < PILES && !rest.isEmpty(); pile++) {
            if (storage.isEmpty(pile)) {
                rest = storage.insert(pile, rest, false);
            }
        }
        if (rest.getCount() != stack.getCount()) {
            slot.set(rest.isEmpty() ? ItemStack.EMPTY : rest);
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return !(slot instanceof CofferSlot) && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return !(slot instanceof CofferSlot);
    }
}
