package it.jdijack.jjcoin.item;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** A coin worth {@link #getValue()} copper. Replaces the four 1.12.2 classes ItemCopperCoin ... ItemDiamondCoin. */
public class CoinItem extends Item {
    private final int value;
    private final ChatFormatting colour;

    public CoinItem(int value, ChatFormatting colour, Properties properties) {
        super(properties);
        this.value = value;
        this.colour = colour;
    }

    public int getValue() {
        return value;
    }

    public static boolean isCoin(ItemStack stack) {
        return stack.getItem() instanceof CoinItem;
    }

    /** Value of one item of this stack, 0 for anything that is not a coin. */
    public static int unitValue(ItemStack stack) {
        return stack.getItem() instanceof CoinItem coin ? coin.value : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("jjcoin.tooltip.value", value).withStyle(colour));
    }
}
