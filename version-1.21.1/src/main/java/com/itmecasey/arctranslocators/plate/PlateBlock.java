package com.itmecasey.arctranslocators.plate;

import com.itmecasey.arctranslocators.Kind;
import com.itmecasey.arctranslocators.ModContent;
import com.itmecasey.arctranslocators.item.LinkerItem;
import com.itmecasey.arctranslocators.item.PlateItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** A faceplate, two pixels deep. FACING points from the plate to the block it is attached to. */
public class PlateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** The second plate sharing the block space, if any, and the side its host is on. */
    public static final EnumProperty<Second> SECOND = EnumProperty.create("second", Second.class);
    public static final EnumProperty<Direction> SECOND_FACING = EnumProperty.create("second_facing", Direction.class);
    /** What the plate on the FACING side is doing. The second plate's mode is part of {@link Second}. */
    public static final EnumProperty<Mode> MODE = EnumProperty.create("mode", Mode.class);
    /** The switch in the settings, for each of the two plates a space can hold. */
    public static final BooleanProperty ON = BooleanProperty.create("on");
    public static final BooleanProperty SECOND_ON = BooleanProperty.create("second_on");
    private static final Map<Direction, VoxelShape> SHAPES = shapes();

    private final Kind kind;

    public PlateBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.DOWN).setValue(MODE, Mode.OFF).setValue(ON, true).setValue(SECOND_ON, true).setValue(SECOND, Second.NONE)
                .setValue(SECOND_FACING, Direction.DOWN));
    }

    /** Off until it is linked; linking makes one end an Import and the other an Export. */
    public enum Mode implements StringRepresentable {
        OFF, IMPORT, EXPORT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Second implements StringRepresentable {
        NONE, ITEM_OFF, ITEM_IMPORT, ITEM_EXPORT, FLUID_OFF, FLUID_IMPORT, FLUID_EXPORT, POWER_OFF, POWER_IMPORT, POWER_EXPORT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        public String item() {
            return name().toLowerCase(Locale.ROOT).split("_")[0] + "_translocator";
        }

        public Mode mode() {
            return Mode.valueOf(name().split("_")[1]);
        }

        public static Second of(Kind kind, Mode mode) {
            return valueOf(kind.name() + "_" + mode.name());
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
        return face == state.getValue(FACING) ? ((PlateBlock) state.getBlock()).kind.id + "_translocator" : state.getValue(SECOND).item();
    }

    public static Kind kind(BlockState state, Direction face) {
        String name = item(state, face);
        return name.startsWith("item") ? Kind.ITEM : name.startsWith("fluid") ? Kind.FLUID : Kind.POWER;
    }

    public static Mode mode(BlockState state, Direction face) {
        return face == state.getValue(FACING) ? state.getValue(MODE) : state.getValue(SECOND).mode();
    }

    /** The same block space with the plate on that side in another mode. */
    public static BlockState withMode(BlockState state, Direction face, Mode mode) {
        return face == state.getValue(FACING) ? state.setValue(MODE, mode) : state.setValue(SECOND, Second.of(kind(state, face), mode));
    }

    public static BooleanProperty onProperty(BlockState state, Direction face) {
        return face == state.getValue(FACING) ? ON : SECOND_ON;
    }

    /** Which of the plates in this space a click at that point was meant for. */
    public static Direction clicked(BlockState state, BlockPos pos, Vec3 hit) {
        Direction best = state.getValue(FACING);
        double nearest = Double.MAX_VALUE;
        for (Direction face : faces(state)) {
            Vec3 middle = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.4375));
            double distance = Math.abs(hit.subtract(middle).dot(Vec3.atLowerCornerOf(face.getNormal())));
            if (distance < nearest) {
                nearest = distance;
                best = face;
            }
        }
        return best;
    }

    private static Map<Direction, VoxelShape> shapes() {
        Map<Direction, VoxelShape> out = new EnumMap<>(Direction.class);
        out.put(Direction.DOWN, box(3, 0, 3, 13, 2, 13));
        out.put(Direction.UP, box(3, 14, 3, 13, 16, 13));
        out.put(Direction.NORTH, box(3, 3, 0, 13, 13, 2));
        out.put(Direction.SOUTH, box(3, 3, 14, 13, 13, 16));
        out.put(Direction.WEST, box(0, 3, 3, 2, 13, 13));
        out.put(Direction.EAST, box(14, 3, 3, 16, 13, 13));
        return out;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, MODE, ON, SECOND, SECOND_FACING, SECOND_ON);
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
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState, LevelAccessor level,
            BlockPos pos, BlockPos neighborPos) {
        if (faces(state).contains(direction) && !hasHost(level, pos, direction)) {
            level.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, direction, neighborState, level, pos, neighborPos);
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
        level.setBlock(pos, keptBlock.defaultBlockState().setValue(FACING, kept).setValue(MODE, mode(level.getBlockState(pos), kept)).setValue(ON, state.getValue(onProperty(state, kept))), 3);
        if (level.getBlockEntity(pos) instanceof PlateBlockEntity now) {
            now.loadCustomOnly(saved, level.registryAccess());
            now.plate(kept).refreshMode();
            now.sync();
        }
        popResource(level, pos, new ItemStack(ModContent.items().get(goneItem)));
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof PlateBlockEntity entity) {
            entity.removing(state);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
        // the loot table gives the first plate back; the second one comes from here
        if (!level.isClientSide() && state.getValue(SECOND) != Second.NONE && !(newState.getBlock() instanceof PlateBlock)) {
            popResource(level, pos, new ItemStack(ModContent.items().get(state.getValue(SECOND).item())));
        }
    }

    /** Any right click opens the settings, except with the Linker or another translocator, which have their own use. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof LinkerItem || stack.getItem() instanceof PlateItem) {
            return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        useWithoutItem(state, level, pos, player, hit);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof PlateBlockEntity entity) {
            entity.plate(clicked(state, pos, hit.getLocation())).open(server);
        }
        return InteractionResult.SUCCESS;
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
