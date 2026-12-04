package it.jdijack.jjcoin.block;

import it.jdijack.jjcoin.JJCoinConfig;
import it.jdijack.jjcoin.ModRegistry;
import it.jdijack.jjcoin.coffer.CofferInsertHandler;
import it.jdijack.jjcoin.coffer.CofferStorage;
import it.jdijack.jjcoin.menu.CofferMenu;
import it.jdijack.jjcoin.team.Teams;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.Nameable;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

public class CofferBlockEntity extends BlockEntity implements MenuProvider, Nameable {
    private final CofferStorage storage = new CofferStorage(this::setChanged);
    @Nullable
    private UUID owner;
    @Nullable
    private Component customName;

    // Lid animation (client). Same speed as 1.12.2: 0.1 per tick.
    private boolean shouldBeOpen;
    private float openness;
    private float oOpenness;

    /** Players with the coffer open (server). Own counter: ContainerOpenersCounter's API differs between mappings. */
    private int openCount;

    private LazyOptional<IItemHandler> insertHandler = LazyOptional.of(() -> new CofferInsertHandler(storage));

    public CofferBlockEntity(BlockPos pos, BlockState state) {
        super(ModRegistry.COFFER_BLOCK_ENTITY.get(), pos, state);
    }

    public CofferStorage getStorage() {
        return storage;
    }

    // ---- owner ----

    @Nullable
    public UUID getOwner() {
        return owner;
    }

    public void setOwner(@Nullable UUID owner) {
        this.owner = owner;
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    public boolean isOwner(Player player) {
        return owner != null && owner.equals(player.getUUID());
    }

    /** In the owner's team (FTB Teams, Open Parties and Claims, ... see Teams). Always false on the client. */
    public boolean isTeammate(Player player) {
        return level instanceof ServerLevel serverLevel && Teams.areTeammates(serverLevel.getServer(), owner, player.getUUID());
    }

    /** May open the coffer and move coins: the owner and their teammates. */
    public boolean canUse(Player player) {
        return isOwner(player) || isTeammate(player);
    }

    /** The owner, an operator, anyone if the coffer has no owner, and anyone at all when raiding is enabled. Teammates can't. */
    public boolean canBreak(Player player) {
        return owner == null || isOwner(player) || player.hasPermissions(2) || JJCoinConfig.raiding();
    }

    /** Someone who would only be allowed in because raiding is enabled (not the owner, a teammate or an operator). */
    public boolean isRaider(Player player) {
        return owner != null && !isOwner(player) && !player.hasPermissions(2) && !isTeammate(player);
    }

    /** Set just before a raid removes the coffer, so only part of the coins drop. */
    private boolean raided;
    private long lastAlertTick = Long.MIN_VALUE;

    /** Game time until which the coin purse can't open this coffer. Not saved: a restart ends the lock. */
    private long purseLockedUntil;

    /** A raider is mining or looting this coffer: lock out the owner's coin purse and warn the owner. */
    public void noteRaidActivity(Player raider) {
        if (level == null || level.isClientSide) {
            return;
        }
        int seconds = JJCoinConfig.purseLockSeconds();
        if (seconds > 0) {
            purseLockedUntil = level.getGameTime() + seconds * 20L;
        }
        alertOwner("jjcoin.chat.raid_started", raider.getDisplayName());
    }

    public boolean isPurseLocked() {
        return level != null && level.getGameTime() < purseLockedUntil;
    }

    public void markRaided() {
        raided = true;
    }

    /** Tells the owner and their teammates, if online, that someone is raiding their coffer (at most every 10 seconds per coffer). */
    public void alertOwner(String key, Component who) {
        if (owner == null || !JJCoinConfig.notifyOwner() || !(level instanceof ServerLevel serverLevel)) {
            return;
        }
        long now = serverLevel.getGameTime();
        if (now - lastAlertTick < 200) {
            return;
        }
        lastAlertTick = now;
        Component message = Component.translatable(key, who, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ())
                .withStyle(ChatFormatting.RED);
        // The owner and their online teammates
        for (ServerPlayer online : serverLevel.getServer().getPlayerList().getPlayers()) {
            if (owner.equals(online.getUUID()) || Teams.areTeammates(serverLevel.getServer(), owner, online.getUUID())) {
                online.displayClientMessage(message, false);
            }
        }
    }

    // ---- coins ----

    /** Total value in copper. */
    public long getTotalValue() {
        return storage.totalValue();
    }

    /** Adds coins worth {@code value} copper, re-sorting the contents into the fewest coins. False if they do not fit. */
    public boolean deposit(long value) {
        return value >= 0 && storage.rebalance(storage.totalValue() + value);
    }

    /** Removes coins worth {@code value} copper, giving change inside the coffer. False if there is not enough. */
    public boolean withdraw(long value) {
        long total = storage.totalValue();
        return value >= 0 && value <= total && storage.rebalance(total - value);
    }

    public void dropContents(Level level, BlockPos pos) {
        if (raided) {
            long loot = storage.totalValue() * JJCoinConfig.lootPercent() / 100;
            if (!storage.rebalance(loot)) {
                storage.drain(); // cannot happen in practice (fewer coins always fit); drop nothing rather than everything
            }
        }
        for (ItemStack stack : storage.drain()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stack);
        }
    }

    // ---- opening and the lid ----

    public void startOpen(Player player) {
        if (remove || player.isSpectator() || level == null) {
            return;
        }
        setOpenCount(Math.max(openCount, 0) + 1);
    }

    public void stopOpen(Player player) {
        if (remove || player.isSpectator() || level == null) {
            return;
        }
        setOpenCount(Math.max(openCount - 1, 0));
    }

    /** Recounts nearby players who still have this coffer open (in case one left without closing it). */
    public void recheckOpen() {
        if (remove || level == null) {
            return;
        }
        int count = level.getEntitiesOfClass(Player.class, new AABB(worldPosition).inflate(5.0)).stream()
                .filter(p -> p.containerMenu instanceof CofferMenu menu && menu.getBlockEntity() == this)
                .mapToInt(p -> 1).sum();
        setOpenCount(count);
    }

    private void setOpenCount(int count) {
        int old = openCount;
        openCount = count;
        if (old == 0 && count > 0) {
            playSound(level, worldPosition, SoundEvents.CHEST_OPEN);
        } else if (old > 0 && count == 0) {
            playSound(level, worldPosition, SoundEvents.CHEST_CLOSE);
        }
        if (old != count) {
            level.blockEvent(worldPosition, getBlockState().getBlock(), 1, count);
        }
        if (count > 0) {
            level.scheduleTick(worldPosition, getBlockState().getBlock(), 5);
        }
    }

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == 1) {
            shouldBeOpen = type > 0;
            return true;
        }
        return super.triggerEvent(id, type);
    }

    public static void lidTick(Level level, BlockPos pos, BlockState state, CofferBlockEntity coffer) {
        coffer.oOpenness = coffer.openness;
        if (coffer.shouldBeOpen) {
            coffer.openness = Math.min(1.0F, coffer.openness + 0.1F);
        } else {
            coffer.openness = Math.max(0.0F, coffer.openness - 0.1F);
        }
    }

    public float getOpenness(float partialTick) {
        return Mth.lerp(partialTick, oOpenness, openness);
    }

    private static void playSound(Level level, BlockPos pos, SoundEvent sound) {
        level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, sound, SoundSource.BLOCKS, 0.5F,
                level.random.nextFloat() * 0.1F + 0.9F);
    }

    // ---- menu and name ----

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new CofferMenu(containerId, inventory, this);
    }

    @Override
    public Component getName() {
        return customName != null ? customName : Component.translatable("container.jjcoin.coffer");
    }

    @Nullable
    @Override
    public Component getCustomName() {
        return customName;
    }

    public void setCustomName(@Nullable Component name) {
        this.customName = name;
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return getName();
    }

    // ---- capabilities: insert-only on the top and sides, nothing underneath ----

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER && side != Direction.DOWN && JJCoinConfig.automationInsert()) {
            return insertHandler.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        insertHandler.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        insertHandler = LazyOptional.of(() -> new CofferInsertHandler(storage));
    }

    // ---- saving and sync ----

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("Coins", storage.save());
        writeShared(tag);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        storage.load(tag.getList("Coins", Tag.TAG_COMPOUND));
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        customName = tag.contains("CustomName", Tag.TAG_STRING) ? Component.Serializer.fromJson(tag.getString("CustomName")) : null;
    }

    private void writeShared(CompoundTag tag) {
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        if (customName != null) {
            tag.putString("CustomName", Component.Serializer.toJson(customName));
        }
    }

    /** Clients get the owner (to show who can break it) and the name, never the coins: those go only to the owner's open menu. */
    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        writeShared(tag);
        return tag;
    }

    @Nullable
    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
