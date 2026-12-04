package it.jdijack.jjcoin.item;

import it.jdijack.jjcoin.JJCoin;
import it.jdijack.jjcoin.JJCoinConfig;
import it.jdijack.jjcoin.ModRegistry;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import it.jdijack.jjcoin.coffer.CofferRegistry;
import it.jdijack.jjcoin.menu.CofferMenu;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;

/**
 * Opens the holder's own coffer from anywhere, in any dimension. It is not linked to a particular coffer or player:
 * a purse picked up by someone else opens their coffer, never yours. New in this port.
 */
public class CoinPurseItem extends Item {
    /** Keeps a remotely opened coffer's chunk loaded; refreshed every tick while the screen is open. */
    private static final TicketType<ChunkPos> TICKET =
            TicketType.create(JJCoin.MOD_ID + ":coin_purse", Comparator.comparingLong(ChunkPos::toLong), 40);

    public CoinPurseItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        if (!JJCoinConfig.purseEnabled()) {
            player.displayClientMessage(Component.translatable("jjcoin.chat.purse_disabled"), true);
            return InteractionResultHolder.fail(stack);
        }
        Optional<CofferBlockEntity> found = CofferRegistry.get(serverPlayer.server).find(serverPlayer.server, player.getUUID());
        if (found.isEmpty()) {
            player.displayClientMessage(Component.translatable("jjcoin.chat.coffer_not_found"), true);
            return InteractionResultHolder.fail(stack);
        }
        CofferBlockEntity coffer = found.get();
        Component problem = reachProblem(player, coffer);
        if (problem != null) {
            player.displayClientMessage(problem, true);
            return InteractionResultHolder.fail(stack);
        }
        int cooldown = JJCoinConfig.purseCooldownSeconds();
        if (cooldown > 0) {
            player.getCooldowns().addCooldown(this, cooldown * 20);
        }
        NetworkHooks.openScreen(serverPlayer,
                new SimpleMenuProvider((id, inventory, p) -> new CofferMenu(id, inventory, coffer, true), coffer.getDisplayName()),
                coffer.getBlockPos());
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.jjcoin.coin_purse.tooltip").withStyle(ChatFormatting.GRAY));
    }

    /** Why this player's purse can't reach the coffer right now, or null if it can. Checked on use and every tick while open. */
    @Nullable
    public static Component reachProblem(Player player, CofferBlockEntity coffer) {
        if (!JJCoinConfig.purseEnabled()) {
            return Component.translatable("jjcoin.chat.purse_disabled");
        }
        if (coffer.isPurseLocked()) {
            return Component.translatable("jjcoin.chat.purse_locked").withStyle(ChatFormatting.RED);
        }
        Level cofferLevel = coffer.getLevel();
        if (cofferLevel == null || cofferLevel.dimension() != player.level().dimension()) {
            return JJCoinConfig.purseCrossDimension() ? null : Component.translatable("jjcoin.chat.purse_other_dimension");
        }
        int maxDistance = JJCoinConfig.purseMaxDistance();
        if (maxDistance > 0 && player.distanceToSqr(Vec3.atCenterOf(coffer.getBlockPos())) > (double) maxDistance * maxDistance) {
            return Component.translatable("jjcoin.chat.purse_too_far", maxDistance);
        }
        return null;
    }

    public static boolean hasPurse(Player player) {
        Inventory inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).is(ModRegistry.COIN_PURSE.get())) {
                return true;
            }
        }
        return false;
    }

    public static void keepLoaded(CofferBlockEntity coffer) {
        if (coffer.getLevel() instanceof ServerLevel level) {
            ChunkPos chunk = new ChunkPos(coffer.getBlockPos());
            level.getChunkSource().addRegionTicket(TICKET, chunk, 1, chunk);
        }
    }
}
