package it.jdijack.jjcoin;

import it.jdijack.jjcoin.block.CofferBlock;
import it.jdijack.jjcoin.block.CofferBlockEntity;
import it.jdijack.jjcoin.item.CoinItem;
import it.jdijack.jjcoin.item.CoinPurseItem;
import it.jdijack.jjcoin.loot.AddTableModifier;
import it.jdijack.jjcoin.menu.CofferMenu;
import com.mojang.serialization.Codec;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModRegistry {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, JJCoin.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, JJCoin.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, JJCoin.MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, JJCoin.MOD_ID);
    private static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, JJCoin.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, JJCoin.MOD_ID);

    // 1.12.2: hardness 2.5, resistance 10000 (explosion-proof), wood sound
    public static final RegistryObject<CofferBlock> COFFER = BLOCKS.register("coffer", () -> new CofferBlock(
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(2.5F, 10000.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()));

    public static final RegistryObject<BlockItem> COFFER_ITEM =
            ITEMS.register("coffer", () -> new BlockItem(COFFER.get(), new Item.Properties()));

    // Coins stack to 50, as in 1.12.2
    public static final RegistryObject<CoinItem> COPPER_COIN = coin("copper_coin", 1, ChatFormatting.DARK_RED);
    public static final RegistryObject<CoinItem> SILVER_COIN = coin("silver_coin", 10, ChatFormatting.DARK_GRAY);
    public static final RegistryObject<CoinItem> GOLD_COIN = coin("gold_coin", 100, ChatFormatting.GOLD);
    public static final RegistryObject<CoinItem> DIAMOND_COIN = coin("diamond_coin", 1000, ChatFormatting.DARK_AQUA);

    public static final RegistryObject<CoinPurseItem> COIN_PURSE =
            ITEMS.register("coin_purse", () -> new CoinPurseItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<BlockEntityType<CofferBlockEntity>> COFFER_BLOCK_ENTITY = BLOCK_ENTITIES.register("coffer",
            () -> BlockEntityType.Builder.of(CofferBlockEntity::new, COFFER.get()).build(null));

    public static final RegistryObject<MenuType<CofferMenu>> COFFER_MENU =
            MENUS.register("coffer", () -> IForgeMenuType.create(CofferMenu::fromNetwork));

    public static final RegistryObject<Codec<AddTableModifier>> ADD_LOOT_TABLE =
            LOOT_MODIFIERS.register("add_loot_table", AddTableModifier.CODEC);

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("jjcoin", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.jjcoin"))
            .icon(() -> new ItemStack(COPPER_COIN.get()))
            .displayItems((params, output) -> {
                output.accept(COFFER_ITEM.get());
                output.accept(COIN_PURSE.get());
                output.accept(COPPER_COIN.get());
                output.accept(SILVER_COIN.get());
                output.accept(GOLD_COIN.get());
                output.accept(DIAMOND_COIN.get());
            })
            .build());

    private ModRegistry() {
    }

    private static RegistryObject<CoinItem> coin(String name, int value, ChatFormatting colour) {
        return ITEMS.register(name, () -> new CoinItem(value, colour, new Item.Properties().stacksTo(50)));
    }

    /** The four coins, most valuable first. */
    public static List<CoinItem> coinsByValueDescending() {
        return Stream.of(COPPER_COIN, SILVER_COIN, GOLD_COIN, DIAMOND_COIN)
                .map(RegistryObject::get)
                .sorted(Comparator.comparingInt(CoinItem::getValue).reversed())
                .toList();
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        LOOT_MODIFIERS.register(modBus);
        TABS.register(modBus);
    }
}
