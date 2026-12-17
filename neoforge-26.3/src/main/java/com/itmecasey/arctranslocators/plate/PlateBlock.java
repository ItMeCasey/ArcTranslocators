package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.ModContent;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A faceplate, three pixels deep. FACING points from the plate to the block it is attached to. */
public class PlateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    private static final Map<Direction, VoxelShape> SHAPES = shapes();

    private final Kind kind;
    private final boolean importing;

    public PlateBlock(Kind kind, boolean importing, Properties properties) {
        super(properties);
        this.kind = kind;
        this.importing = importing;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN));
    }

    private static Map<Direction, VoxelShape> shapes() {
        Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
        out.put(Direction.DOWN, box(0, 0, 0, 16, 3, 16));
        out.put(Direction.UP, box(0, 13, 0, 16, 16, 16));
        out.put(Direction.NORTH, box(0, 0, 0, 16, 16, 3));
        out.put(Direction.SOUTH, box(0, 0, 13, 16, 16, 16));
        out.put(Direction.WEST, box(0, 0, 0, 3, 16, 16));
        out.put(Direction.EAST, box(13, 0, 0, 16, 16, 16));
        return out;
    }

    public Kind kind() {
        return kind;
    }

    public boolean isImport() {
        return importing;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(FACING));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState host = level.getBlockState(pos.relative(state.getValue(FACING)));
        return !host.isAir() && !host.canBeReplaced() && !(host.getBlock() instanceof PlateBlock);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction == state.getValue(FACING) && !state.canSurvive(level, pos)) {
            ticks.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || !importing || type != ModContent.plateType()) {
            return null;
        }
        return (l, p, s, be) -> ((PlateBlockEntity) be).serverTick();
    }
}
