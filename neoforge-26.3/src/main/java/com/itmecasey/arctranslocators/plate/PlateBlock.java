package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.Names;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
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
    /** The second plate sharing the block space, if any, and the side its host is on. */
    public static final EnumProperty<Second> SECOND = EnumProperty.create("second", Second.class);
    public static final EnumProperty<Direction> SECOND_FACING = EnumProperty.create("second_facing", Direction.class);
    private static final Map<Direction, VoxelShape> SHAPES = shapes();

    private final Kind kind;
    private final boolean importing;

    public PlateBlock(Kind kind, boolean importing, Properties properties) {
        super(properties);
        this.kind = kind;
        this.importing = importing;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(SECOND, Second.NONE)
                .setValue(SECOND_FACING, Direction.DOWN));
    }

    public enum Second implements StringRepresentable {
        NONE, ITEM_IMPORT, ITEM_EXPORT, FLUID_IMPORT, FLUID_EXPORT, POWER_IMPORT, POWER_EXPORT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String item() {
            return Names.PLATES.get(ordinal() - 1);
        }

        public static Second of(String item) {
            return values()[Names.PLATES.indexOf(item) + 1];
        }
    }

    /** The sides of this block space that have a plate. */
    public static List<Direction> faces(BlockState state) {
        if (!(state.getBlock() instanceof PlateBlock)) {
            return List.of();
        }
        return state.getValue(SECOND) == Second.NONE ? List.of(state.getValue(FACING))
                : List.of(state.getValue(FACING), state.getValue(SECOND_FACING));
    }

    /** The registry name of the plate on that side. */
    public static String item(BlockState state, Direction face) {
        if (face == state.getValue(FACING)) {
            PlateBlock block = (PlateBlock) state.getBlock();
            return block.kind.id + (block.importing ? "_import" : "_export") + "_translocator";
        }
        return state.getValue(SECOND).item();
    }

    public static Kind kind(BlockState state, Direction face) {
        String name = item(state, face);
        return name.startsWith("item") ? Kind.ITEM : name.startsWith("fluid") ? Kind.FLUID : Kind.POWER;
    }

    public static boolean isImport(BlockState state, Direction face) {
        return item(state, face).contains("import");
    }

    /** Which of the plates in this space a click at that point was meant for. */
    public static Direction clicked(BlockState state, BlockPos pos, Vec3 hit) {
        Direction best = state.getValue(FACING);
        double nearest = Double.MAX_VALUE;
        for (Direction face : faces(state)) {
            Vec3 middle = Vec3.atCenterOf(pos).add(face.getUnitVec3().scale(0.40625));
            double distance = Math.abs(hit.subtract(middle).dot(face.getUnitVec3()));
            if (distance < nearest) {
                nearest = distance;
                best = face;
            }
        }
        return best;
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

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, SECOND, SECOND_FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = defaultBlockState().setValue(FACING, context.getClickedFace().getOpposite());
        return state.canSurvive(context.getLevel(), context.getClickedPos()) ? state : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = SHAPES.get(state.getValue(FACING));
        return state.getValue(SECOND) == Second.NONE ? shape : Shapes.or(shape, SHAPES.get(state.getValue(SECOND_FACING)));
    }

    /** Whether a plate can hold on to the block on that side of {@code pos}. */
    public static boolean hasHost(LevelReader level, BlockPos pos, Direction face) {
        BlockState host = level.getBlockState(pos.relative(face));
        return !host.isAir() && !host.canBeReplaced() && !(host.getBlock() instanceof PlateBlock);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction face : faces(state)) {
            if (hasHost(level, pos, face)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
            Direction direction, BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (faces(state).contains(direction) && !hasHost(level, pos, direction)) {
            ticks.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        dropUnsupported(state, level, pos);
    }

    /** A plate whose host block is gone falls off; the other plate in the space, if there is one, stays as it was. */
    public static void dropUnsupported(BlockState state, ServerLevel level, BlockPos pos) {
        List<Direction> faces = faces(state);
        List<Direction> lost = faces.stream().filter(face -> !hasHost(level, pos, face)).toList();
        if (lost.isEmpty()) {
            return;
        }
        if (lost.size() == faces.size() || !(level.getBlockEntity(pos) instanceof PlateBlockEntity entity)) {
            level.destroyBlock(pos, true);
            return;
        }
        Direction gone = lost.get(0);
        Direction kept = faces.get(0) == gone ? faces.get(1) : faces.get(0);
        String goneItem = item(state, gone);
        Block keptBlock = ModContent.blocks().get(item(state, kept));
        entity.plate(gone).removed();
        entity.plate(kept);
        CompoundTag saved = entity.saveWithoutMetadata(level.registryAccess());
        saved.remove(gone.getName());
        // taken out of the old block entity first, so changing the block does not drop or unlink the plate that stays
        entity.forget(kept);
        entity.forget(gone);
        level.setBlock(pos, keptBlock.defaultBlockState().setValue(FACING, kept), 3);
        if (level.getBlockEntity(pos) instanceof PlateBlockEntity now) {
            now.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
            now.sync();
        }
        popResource(level, pos, new ItemStack(ModContent.items().get(goneItem)));
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        // the loot table gives the first plate back; the second one comes from here
        if (state.getValue(SECOND) != Second.NONE && !(level.getBlockState(pos).getBlock() instanceof PlateBlock)) {
            popResource(level, pos, new ItemStack(ModContent.items().get(state.getValue(SECOND).item())));
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != ModContent.plateType()) {
            return null;
        }
        return (l, p, s, be) -> ((PlateBlockEntity) be).serverTick();
    }
}
