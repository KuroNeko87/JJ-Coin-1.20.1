package it.jdijack.jjcoin.team;

import com.mojang.authlib.GameProfile;
import com.mojang.logging.LogUtils;
import it.jdijack.jjcoin.JJCoinConfig;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import javax.annotation.Nullable;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;

/**
 * Who counts as a coffer owner's teammate. Teammates can open the coffer (not break it), are never raiders, and get
 * raid alerts.
 *
 * <p>Built in: FTB Teams, Open Parties and Claims, and vanilla scoreboard teams. The mods are reached by reflection,
 * so none of them is a dependency, and an API change in one of them only turns that integration off (with a log
 * warning) instead of crashing. Other mods can add their own team system with {@link #register}.
 */
public final class Teams {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** A team system: answers whether two players share a team. Called on the server thread only. */
    public interface Provider {
        String name();

        /** Off in the config, or its mod is not installed. */
        boolean isActive();

        boolean areTeammates(MinecraftServer server, UUID first, UUID second);
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>(List.of(
            new ReflectiveProvider("FTB Teams", "ftbteams", JJCoinConfig::ftbTeams, Teams::ftbTeams),
            new ReflectiveProvider("Open Parties and Claims", "openpartiesandclaims", JJCoinConfig::openPartiesAndClaims, Teams::openPac),
            new Provider() {
                @Override
                public String name() {
                    return "vanilla scoreboard teams";
                }

                @Override
                public boolean isActive() {
                    return JJCoinConfig.vanillaTeams();
                }

                @Override
                public boolean areTeammates(MinecraftServer server, UUID first, UUID second) {
                    PlayerTeam a = scoreboardTeam(server, first);
                    return a != null && a == scoreboardTeam(server, second);
                }
            }));

    private Teams() {
    }

    /** For other mods: add a team system. */
    public static void register(Provider provider) {
        PROVIDERS.add(provider);
    }

    public static boolean areTeammates(@Nullable MinecraftServer server, @Nullable UUID first, @Nullable UUID second) {
        if (server == null || first == null || second == null || first.equals(second) || !JJCoinConfig.teamsEnabled()) {
            return false;
        }
        for (Provider provider : PROVIDERS) {
            try {
                if (provider.isActive() && provider.areTeammates(server, first, second)) {
                    return true;
                }
            } catch (RuntimeException e) {
                LOGGER.warn("JJ Coin: team check with {} failed", provider.name(), e);
            }
        }
        return false;
    }

    // ---- vanilla ----

    @Nullable
    private static PlayerTeam scoreboardTeam(MinecraftServer server, UUID player) {
        Optional<GameProfile> profile = server.getProfileCache() == null ? Optional.empty() : server.getProfileCache().get(player);
        return profile.map(p -> server.getScoreboard().getPlayersTeam(p.getName())).orElse(null);
    }

    // ---- FTB Teams: FTBTeamsAPI.api().getManager().arePlayersInSameTeam(a, b) ----

    private static boolean ftbTeams(MinecraftServer server, UUID first, UUID second) throws ReflectiveOperationException {
        Object api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api").invoke(null);
        Method loaded = publicMethod(api, "isManagerLoaded");
        if (loaded != null && !(Boolean) loaded.invoke(api)) {
            return false;
        }
        Object manager = Objects.requireNonNull(publicMethod(api, "getManager"), "getManager").invoke(api);
        Method same = Objects.requireNonNull(publicMethod(manager, "arePlayersInSameTeam", UUID.class, UUID.class), "arePlayersInSameTeam");
        return (Boolean) same.invoke(manager, first, second);
    }

    // ---- Open Parties and Claims: OpenPACServerAPI.get(server).getPartyManager().getPartyByMember(uuid).getId() ----

    private static boolean openPac(MinecraftServer server, UUID first, UUID second) throws ReflectiveOperationException {
        Object api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI")
                .getMethod("get", MinecraftServer.class).invoke(null, server);
        Object parties = Objects.requireNonNull(publicMethod(api, "getPartyManager"), "getPartyManager").invoke(api);
        Method byMember = Objects.requireNonNull(publicMethod(parties, "getPartyByMember", UUID.class), "getPartyByMember");
        Object a = byMember.invoke(parties, first);
        Object b = byMember.invoke(parties, second);
        if (a == null || b == null) {
            return false;
        }
        Method id = Objects.requireNonNull(publicMethod(a, "getId"), "getId");
        return Objects.equals(id.invoke(a), id.invoke(b));
    }

    /** A method callable on {@code target}, looked up on its public interfaces or superclasses (implementations are often non-public). */
    @Nullable
    private static Method publicMethod(Object target, String name, Class<?>... parameters) {
        for (Class<?> type = target.getClass(); type != null; type = type.getSuperclass()) {
            Method found = publicMethod(type, name, parameters);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @Nullable
    private static Method publicMethod(Class<?> type, String name, Class<?>... parameters) {
        if (Modifier.isPublic(type.getModifiers())) {
            try {
                return type.getMethod(name, parameters);
            } catch (NoSuchMethodException ignored) {
                // try the interfaces
            }
        }
        for (Class<?> parent : type.getInterfaces()) {
            Method found = publicMethod(parent, name, parameters);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    @FunctionalInterface
    private interface Check {
        boolean test(MinecraftServer server, UUID first, UUID second) throws ReflectiveOperationException;
    }

    /** A soft integration: active when its mod is loaded and its config switch is on; turns itself off if the mod's API has changed. */
    private static final class ReflectiveProvider implements Provider {
        private final String name;
        private final String modId;
        private final BooleanSupplier enabled;
        private final Check check;
        private volatile boolean broken;

        ReflectiveProvider(String name, String modId, BooleanSupplier enabled, Check check) {
            this.name = name;
            this.modId = modId;
            this.enabled = enabled;
            this.check = check;
        }

        @Override
        public String name() {
            return name;
        }

        @Override
        public boolean isActive() {
            return !broken && enabled.getAsBoolean() && ModList.get().isLoaded(modId);
        }

        @Override
        public boolean areTeammates(MinecraftServer server, UUID first, UUID second) {
            try {
                return check.test(server, first, second);
            } catch (ReflectiveOperationException | LinkageError | ClassCastException | NullPointerException e) {
                broken = true;
                LOGGER.warn("JJ Coin: {} support turned off, its API did not match what was expected", name, e);
                return false;
            }
        }
    }
}
