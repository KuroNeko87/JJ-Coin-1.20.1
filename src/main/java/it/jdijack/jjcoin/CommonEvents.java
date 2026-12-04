package it.jdijack.jjcoin;

import it.jdijack.jjcoin.block.CofferBlock;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import it.jdijack.jjcoin.coffer.CofferRegistry;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** One coffer per player, and only its owner may break it unless raiding is enabled (1.12.2 EventsHandler). */
@Mod.EventBusSubscriber(modid = JJCoin.MOD_ID)
public final class CommonEvents {
    private CommonEvents() {
    }

    /** Runs last, so protection mods that cancel the placement get their say first. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getPlacedBlock().getBlock() instanceof CofferBlock)
                || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof Player player)) {
            return;
        }
        CofferRegistry registry = CofferRegistry.get(level.getServer());
        if (registry.find(level.getServer(), player.getUUID()).isPresent()) {
            player.displayClientMessage(Component.translatable("jjcoin.chat.can_not_place"), false);
            event.setCanceled(true); // Forge puts the block back and keeps the item in the player's hand
            return;
        }
        if (level.getBlockEntity(event.getPos()) instanceof CofferBlockEntity coffer) {
            coffer.setOwner(player.getUUID());
            registry.set(player.getUUID(), GlobalPos.of(level.dimension(), event.getPos()));
        }
    }

    /** Runs last, so a protection mod that cancels the break doesn't leave the coffer marked as raided. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getState().getBlock() instanceof CofferBlock
                && event.getLevel().getBlockEntity(event.getPos()) instanceof CofferBlockEntity coffer) {
            if (!coffer.canBreak(event.getPlayer())) {
                event.getPlayer().displayClientMessage(Component.translatable("jjcoin.chat.can_not_break"), false);
                event.setCanceled(true);
            } else if (coffer.isRaider(event.getPlayer())) {
                coffer.markRaided();
                coffer.alertOwner("jjcoin.chat.raid_broken", event.getPlayer().getDisplayName());
            }
        }
    }
}
