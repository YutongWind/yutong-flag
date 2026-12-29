package com.yutong.flag.block;

import com.yutong.flag.config.FlagConfig;
import com.yutong.flag.logic.FlagService;
import com.yutong.flag.logic.FlagSnapshot;
import com.yutong.flag.network.OpenControlGuiPacket;
import com.yutong.flag.network.ModNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * The flag-system core. Placing this block immediately creates its saved system
 * and visual flag; breaking it removes them. Base, shaft and finial are decorative.
 */
public class SpecialFlagBlock extends Block implements EntityBlock, SimpleWaterloggedBlock {
    public static final BooleanProperty ACTIVATED = BooleanProperty.create("activated");
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** One collision/outline shape per horizontal facing, rotated from the native north model. */
    private final Map<Direction, VoxelShape> shapes;

    public SpecialFlagBlock(Properties properties, VoxelShape shape) {
        super(properties);
        EnumMap<Direction, VoxelShape> oriented = new EnumMap<>(Direction.class);
        oriented.put(Direction.NORTH, shape);
        oriented.put(Direction.EAST, rotateClockwise(shape));
        oriented.put(Direction.SOUTH, rotateClockwise(rotateClockwise(shape)));
        oriented.put(Direction.WEST, rotateClockwise(rotateClockwise(rotateClockwise(shape))));
        this.shapes = Map.copyOf(oriented);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(ACTIVATED, Boolean.TRUE)
                .setValue(FACING, Direction.NORTH)
                .setValue(WATERLOGGED, Boolean.FALSE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVATED, FACING, WATERLOGGED);
    }

    /** Rotate the native north-facing boxes one quarter turn clockwise as seen from above. */
    private static VoxelShape rotateClockwise(VoxelShape source) {
        VoxelShape rotated = Shapes.empty();
        for (AABB box : source.toAabbs()) {
            double x1 = 1.0D - box.maxZ;
            double x2 = 1.0D - box.minZ;
            double z1 = box.minX;
            double z2 = box.maxX;
            rotated = Shapes.or(rotated, Shapes.box(x1, box.minY, z1, x2, box.maxY, z2));
        }
        return rotated;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        FluidState fluid = context.getLevel().getFluidState(context.getClickedPos());
        return this.defaultBlockState()
                // Kept in the blockstate only for old resource/world compatibility. New cores are live on placement.
                .setValue(ACTIVATED, Boolean.TRUE)
                // The crank points towards the placer's right hand.
                .setValue(FACING, context.getHorizontalDirection().getClockWise())
                .setValue(WATERLOGGED, fluid.getType() == Fluids.WATER);
    }

    @Override
    public FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED)
                ? Fluids.WATER.getSource(false)
                : super.getFluidState(state);
    }

    @Override
    public boolean canPlaceLiquid(net.minecraft.world.level.BlockGetter level, BlockPos pos, BlockState state,
                                  Fluid fluid) {
        return SimpleWaterloggedBlock.super.canPlaceLiquid(level, pos, state, fluid);
    }

    @Override
    @SuppressWarnings("deprecation")
    public BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                  LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (state.getValue(WATERLOGGED)) {
            level.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
    }

    @Override
    public VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                               CollisionContext context) {
        return this.shapes.get(state.getValue(FACING));
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos,
                                        CollisionContext context) {
        return this.shapes.get(state.getValue(FACING));
    }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SpecialFlagBlockEntity(pos, state);
    }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                  net.minecraft.world.level.block.entity.BlockEntityType<T> type) {
        if (level.isClientSide) { return null; }
        return (level1, pos, state1, entity) -> SpecialFlagBlockEntity.serverTick(level1, pos, state1, (SpecialFlagBlockEntity) entity);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player,
                                 InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)
                || !(level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole)) {
            return InteractionResult.PASS;
        }
        // onLoad normally creates the system already. This idempotent call also covers a core whose
        // initial placement hook was skipped by a world-editing tool.
        FlagService.ensureCore(serverLevel, pos, pole);
        InteractionHand panelHand = player.getMainHandItem().getItem() instanceof com.yutong.flag.item.FlagControlPanelItem
                ? InteractionHand.MAIN_HAND : player.getOffhandItem().getItem() instanceof com.yutong.flag.item.FlagControlPanelItem
                ? InteractionHand.OFF_HAND : null;
        if (panelHand != null) {
            if (!player.isShiftKeyDown()) {
                com.yutong.flag.item.FlagControlPanelItem.openPanel(serverPlayer, panelHand);
                return InteractionResult.CONSUME;
            }
            if (pole.isActivated() && pole.getRecord() != null
                    && FlagService.isCoreStillValid(serverLevel, pos, pole)) {
                boolean rebound = com.yutong.flag.item.FlagControlPanelItem.bindToCore(serverPlayer, panelHand, pole.getRecord());
                return rebound ? InteractionResult.CONSUME : InteractionResult.FAIL;
            }
        }
        // No item is consumed. The core opens its own console; missing visuals are reported rather than duplicated.
        return this.tryOpenGui(serverPlayer, pos) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && server.getBlockEntity(pos) instanceof SpecialFlagBlockEntity core) {
            // Creative Ctrl+pick copies BlockEntityTag into the item. A newly placed
            // core must never inherit that identity, record, rule or motion. onLoad
            // may have made a fresh system before the copied tag was merged; wipe
            // it here and let ensureCore clean up the temporary fresh entry/entity.
            core.resetFlagData();
            FlagService.ensureCore(server, pos, core);
        }
    }

    private boolean tryOpenGui(ServerPlayer player, BlockPos pos) {
        if (!FlagConfig.enableControlGui()) {
            return false;
        }
        if (!FlagService.withinInteractionRange(player, pos)) {
            FlagService.debug("GUI open at {} rejected: too far", pos);
            return false;
        }
        FlagSnapshot snapshot = FlagService.snapshot(player, pos);
        ModNetwork.sendOpenGui(player, new OpenControlGuiPacket(com.yutong.flag.logic.ControlTarget.core(player.serverLevel().dimension(), pos), snapshot, true, -1));
        FlagService.sendGallery(player);
        return true;
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean isMoving) {
        if (!state.is(newState.getBlock()) && level instanceof ServerLevel serverLevel
                && level.getBlockEntity(pos) instanceof SpecialFlagBlockEntity pole) {
            pole.onPoleBroken(serverLevel);
        }
        super.onRemove(state, level, pos, newState, isMoving);
    }
}
