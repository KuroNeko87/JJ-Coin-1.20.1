package it.jdijack.jjcoin.coffer;

import it.jdijack.jjcoin.block.CofferBlockEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Which coffer belongs to which player (one each). Saved with the world in data/jjcoin_coffers.dat.
 *
 * <p>1.12.2 kept the coffer position in a player capability and read other players' .dat files for
 * {@code /coin balance <player>}; a world-level table works for offline players and survives a coffer being
 * removed by other means (stale entries are dropped the next time they are looked up).
 */
public class CofferRegistry extends SavedData {
    private static final String NAME = "jjcoin_coffers";

    private final Map<UUID, GlobalPos> coffers = new HashMap<>();

    public static CofferRegistry get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(CofferRegistry::load, CofferRegistry::new, NAME);
    }

    /** The player's coffer if it still stands (loads its chunk if needed); forgets the entry otherwise. */
    public Optional<CofferBlockEntity> find(MinecraftServer server, UUID owner) {
        GlobalPos pos = coffers.get(owner);
        if (pos == null) {
            return Optional.empty();
        }
        ServerLevel level = server.getLevel(pos.dimension());
        if (level != null && level.getBlockEntity(pos.pos()) instanceof CofferBlockEntity coffer && owner.equals(coffer.getOwner())) {
            return Optional.of(coffer);
        }
        coffers.remove(owner);
        setDirty();
        return Optional.empty();
    }

    public void set(UUID owner, GlobalPos pos) {
        coffers.put(owner, pos);
        setDirty();
    }

    public void remove(UUID owner) {
        if (coffers.remove(owner) != null) {
            setDirty();
        }
    }

    /** Forgets the owner's entry only if it points at {@code pos}. */
    public void removeIfAt(UUID owner, GlobalPos pos) {
        if (pos.equals(coffers.get(owner))) {
            coffers.remove(owner);
            setDirty();
        }
    }

    private static CofferRegistry load(CompoundTag tag) {
        CofferRegistry registry = new CofferRegistry();
        ListTag list = tag.getList("Coffers", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.hasUUID("Owner")) {
                continue;
            }
            UUID owner = entry.getUUID("Owner");
            GlobalPos.CODEC.parse(NbtOps.INSTANCE, entry.get("Pos")).result().ifPresent(pos -> registry.coffers.put(owner, pos));
        }
        return registry;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        coffers.forEach((owner, pos) -> GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).result().ifPresent(encoded -> {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("Owner", owner);
            entry.put("Pos", encoded);
            list.add(entry);
        }));
        tag.put("Coffers", list);
        return tag;
    }
}
