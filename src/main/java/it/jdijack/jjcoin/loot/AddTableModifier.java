package it.jdijack.jjcoin.loot;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

/**
 * Global loot modifier {@code jjcoin:add_loot_table}: when its conditions pass, rolls another loot table with the same
 * context and adds the result. JJ Coin uses it for mob coin drops (data/jjcoin/loot_modifiers/mob_coins/*.json), so
 * datapacks can change which mobs drop coins (entity type tags), how many (loot tables), or turn it off.
 *
 * <pre>
 * { "type": "jjcoin:add_loot_table", "conditions": [ ... ], "table": "jjcoin:coin_drops/common" }
 * </pre>
 */
public class AddTableModifier extends LootModifier {
    public static final Supplier<Codec<AddTableModifier>> CODEC = Suppliers.memoize(() -> RecordCodecBuilder.create(instance ->
            codecStart(instance)
                    .and(ResourceLocation.CODEC.fieldOf("table").forGetter(modifier -> modifier.table))
                    .apply(instance, AddTableModifier::new)));

    private final ResourceLocation table;

    public AddTableModifier(LootItemCondition[] conditions, ResourceLocation table) {
        super(conditions);
        this.table = table;
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> generatedLoot, LootContext context) {
        // Raw roll: global modifiers are not applied again to the extra table, so this can't loop
        LootTable extra = context.getResolver().getLootTable(table);
        extra.getRandomItemsRaw(context, generatedLoot::add);
        return generatedLoot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() {
        return CODEC.get();
    }
}
