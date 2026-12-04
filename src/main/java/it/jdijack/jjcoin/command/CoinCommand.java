package it.jdijack.jjcoin.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import it.jdijack.jjcoin.JJCoinConfig;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import it.jdijack.jjcoin.coffer.CofferRegistry;
import java.util.Optional;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.GameProfileArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * /coin                         help
 * /coin balance [player]        coins in your (or, with the configured permission, a player's) coffer
 * /coin coffer                  where your coffer is
 * /coin coffer remove player    configured permission (operators by default): unlink a player's coffer so they can place a new one
 */
public final class CoinCommand {
    private CoinCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("coin")
                .executes(CoinCommand::help)
                .then(Commands.literal("balance")
                        .executes(ctx -> balance(ctx, ctx.getSource().getPlayerOrException().getGameProfile(), true))
                        .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                .requires(source -> source.hasPermission(JJCoinConfig.balanceOthersPermission()))
                                .executes(ctx -> {
                                    int found = 0;
                                    for (GameProfile profile : GameProfileArgument.getGameProfiles(ctx, "player")) {
                                        found += balance(ctx, profile, false);
                                    }
                                    return found;
                                })))
                .then(Commands.literal("coffer")
                        .executes(CoinCommand::where)
                        .then(Commands.literal("remove")
                                .requires(source -> source.hasPermission(JJCoinConfig.removePermission()))
                                .then(Commands.argument("player", GameProfileArgument.gameProfile())
                                        .executes(CoinCommand::remove)))));
    }

    private static int help(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.translatable("jjcoin.command.help.0"), false);
        source.sendSuccess(() -> Component.literal("    ").append(Component.translatable(
                source.hasPermission(JJCoinConfig.balanceOthersPermission()) ? "jjcoin.command.help.1" : "jjcoin.command.help.1_own")), false);
        source.sendSuccess(() -> Component.literal("    ").append(Component.translatable("jjcoin.command.help.2")), false);
        if (source.hasPermission(JJCoinConfig.removePermission())) {
            source.sendSuccess(() -> Component.literal("    ").append(Component.translatable("jjcoin.command.help.3")), false);
        }
        return 1;
    }

    private static int balance(CommandContext<CommandSourceStack> ctx, GameProfile profile, boolean own) {
        CommandSourceStack source = ctx.getSource();
        Optional<CofferBlockEntity> coffer = CofferRegistry.get(source.getServer()).find(source.getServer(), profile.getId());
        if (coffer.isEmpty()) {
            source.sendFailure(own ? Component.translatable("jjcoin.chat.coffer_not_found")
                    : Component.translatable("jjcoin.command.no_coffer_player", profile.getName()));
            return 0;
        }
        long value = coffer.get().getTotalValue();
        source.sendSuccess(() -> own ? Component.translatable("jjcoin.command.your_balance", value)
                : Component.translatable("jjcoin.command.player_balance", profile.getName(), value), false);
        return 1;
    }

    private static int where(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        ServerPlayer player = source.getPlayerOrException();
        Optional<CofferBlockEntity> coffer = CofferRegistry.get(source.getServer()).find(source.getServer(), player.getUUID());
        if (coffer.isEmpty()) {
            source.sendFailure(Component.translatable("jjcoin.chat.coffer_not_found"));
            return 0;
        }
        BlockPos pos = coffer.get().getBlockPos();
        String dimension = coffer.get().getLevel() == null ? "?" : coffer.get().getLevel().dimension().location().toString();
        source.sendSuccess(() -> Component.translatable("jjcoin.command.coffer_at", pos.getX(), pos.getY(), pos.getZ(), dimension), false);
        return 1;
    }

    private static int remove(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        CommandSourceStack source = ctx.getSource();
        CofferRegistry registry = CofferRegistry.get(source.getServer());
        int removed = 0;
        for (GameProfile profile : GameProfileArgument.getGameProfiles(ctx, "player")) {
            Optional<CofferBlockEntity> coffer = registry.find(source.getServer(), profile.getId());
            if (coffer.isEmpty()) {
                source.sendFailure(Component.translatable("jjcoin.command.no_coffer_player", profile.getName()));
                continue;
            }
            BlockPos pos = coffer.get().getBlockPos();
            long value = coffer.get().getTotalValue();
            coffer.get().setOwner(null);
            registry.remove(profile.getId());
            source.sendSuccess(() -> Component.translatable("jjcoin.command.removed", profile.getName(),
                    pos.getX(), pos.getY(), pos.getZ(), value), true);
            removed++;
        }
        return removed;
    }
}
