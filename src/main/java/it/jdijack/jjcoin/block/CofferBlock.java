package it.jdijack.jjcoin.block;

import it.jdijack.jjcoin.JJCoinConfig;
import it.jdijack.jjcoin.ModRegistry;
import it.jdijack.jjcoin.coffer.CofferRegistry;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

/**
 * A personal coffer. Each player can own one; only the owner and their teammates can open it, only the owner (or an operator) can break
 * it, and mobs such as the Wither cannot destroy it. Ownership is set when it is placed (see CommonEvents), or by the
 * first player to open a coffer that has no owner (placed by command, or unlinked with /coin coffer remove).
 */
public class CofferBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 14.0, 15.0);

    public CofferBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return RenderShape.ENTITYBLOCK_ANIMATED;
    }

    @Override
    public boolean isPathfindable(BlockState state, BlockGetter level, BlockPos pos, PathComputationType type) {
        return false;
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CofferBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? createTickerHelper(type, ModRegistry.COFFER_BLOCK_ENTITY.get(), CofferBlockEntity::lidTick) : null;
    }

    @Override
    public void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) {
            coffer.recheckOpen();
        }
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (stack.hasCustomHoverName() && level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) {
            coffer.setCustomName(stack.getHoverName());
        }
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        // Like a chest, a solid block on top keeps it shut
        BlockPos above = pos.above();
        if (level.getBlockState(above).isRedstoneConductor(level, above)) {
            return InteractionResult.CONSUME;
        }
        if (!(level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) || !(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.PASS;
        }
        if (coffer.getOwner() == null) {
            CofferRegistry registry = CofferRegistry.get(serverPlayer.server);
            if (registry.find(serverPlayer.server, player.getUUID()).isPresent()) {
                player.displayClientMessage(Component.translatable("jjcoin.chat.can_not_place"), false);
                return InteractionResult.CONSUME;
            }
            coffer.setOwner(player.getUUID());
            registry.set(player.getUUID(), GlobalPos.of(level.dimension(), pos));
            player.displayClientMessage(Component.translatable("jjcoin.chat.coffer_claimed"), false);
        }
        if (!coffer.canUse(player)) {
            if (!JJCoinConfig.raidersCanOpen()) {
                player.displayClientMessage(Component.translatable("jjcoin.chat.can_not_open_other_coffer"), false);
                return InteractionResult.CONSUME;
            }
            coffer.alertOwner("jjcoin.chat.raid_opened", player.getDisplayName()); // before the lock's own (throttled) alert
            coffer.noteRaidActivity(player);
        }
        NetworkHooks.openScreen(serverPlayer, coffer, pos);
        return InteractionResult.CONSUME;
    }

    /** Players who may not break it cannot even start mining it (the owner is synced to clients). */
    @Override
    public float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) {
            if (!coffer.canBreak(player)) {
                return 0.0F;
            }
            if (coffer.isRaider(player)) {
                // Called every tick on the server while the raider is mining
                coffer.noteRaidActivity(player);
                return (float) (super.getDestroyProgress(state, player, level, pos) / JJCoinConfig.breakTimeMultiplier());
            }
        }
        return super.getDestroyProgress(state, player, level, pos);
    }

    /** Explosion-proof (10000, as in 1.12.2) unless the server enables raiding with explosions; then as weak as a chest. */
    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return JJCoinConfig.explosions() ? 2.5F : super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    public void onBlockExploded(BlockState state, Level level, BlockPos pos, Explosion explosion) {
        if (level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) {
            coffer.markRaided();
            Entity cause = explosion.getIndirectSourceEntity();
            coffer.alertOwner("jjcoin.chat.raid_exploded",
                    cause != null ? cause.getDisplayName() : Component.translatable("jjcoin.chat.raid_unknown"));
        }
        super.onBlockExploded(state, level, pos, explosion);
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock())) {
            if (level instanceof ServerLevel serverLevel && level.getBlockEntity(pos) instanceof CofferBlockEntity coffer) {
                coffer.dropContents(level, pos);
                if (coffer.getOwner() != null) {
                    CofferRegistry.get(serverLevel.getServer()).removeIfAt(coffer.getOwner(), GlobalPos.of(level.dimension(), pos));
                }
            }
            super.onRemove(state, level, pos, newState, isMoving);
        }
    }
}
