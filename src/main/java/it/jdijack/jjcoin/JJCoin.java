package it.jdijack.jjcoin;

import it.jdijack.jjcoin.command.CoinCommand;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

/** JJ Coin: four coins and a personal coffer that holds 500 coins per slot. Unofficial 1.20.1 port. */
@Mod(JJCoin.MOD_ID)
public final class JJCoin {
    public static final String MOD_ID = "jjcoin";

    public JJCoin() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        ModRegistry.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.SERVER, JJCoinConfig.SPEC);
        MinecraftForge.EVENT_BUS.addListener((RegisterCommandsEvent event) -> CoinCommand.register(event.getDispatcher()));
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
