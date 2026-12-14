package com.kskeskin.backrooms.world;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;
import net.minecraft.world.phys.AABB;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;

/** Chunk generator for Level 5, the metro tunnels (see {@link Level5Layout}). Dimension min_y = 0, height 16. */
public class Level5ChunkGenerator extends ChunkGenerator {
	public static final ResourceKey<Biome> BIOME = ResourceKey.create(Registries.BIOME, BackroomsMod.id("level5"));

	public static final MapCodec<Level5ChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME))
					.apply(instance, instance.stable(Level5ChunkGenerator::new)));

	private static final Direction[] DIRS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	public Level5ChunkGenerator(HolderGetter<Biome> biomes) {
		super(new FixedBiomeSource(biomes.getOrThrow(BIOME)));
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	/** An anvil turned so its long top runs along the given axis. */
	private static BlockState rail(Direction.Axis axis) {
		BlockState east = Blocks.ANVIL.defaultBlockState().setValue(AnvilBlock.FACING, Direction.EAST);
		AABB b = east.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).bounds();
		boolean eastRunsZ = b.maxZ - b.minZ >= b.maxX - b.minX;
		boolean wantZ = axis == Direction.Axis.Z;
		return eastRunsZ == wantZ ? east : east.setValue(AnvilBlock.FACING, Direction.NORTH);
	}

	private static BlockState bars(Direction.Axis axis) {
		BlockState s = Blocks.IRON_BARS.defaultBlockState();
		if (axis == Direction.Axis.X) return s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true);
		return s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
	}

	private static BlockState door(Block block, Direction facing, boolean upper) {
		return block.defaultBlockState().setValue(DoorBlock.FACING, facing)
				.setValue(DoorBlock.HALF, upper ? DoubleBlockHalf.UPPER : DoubleBlockHalf.LOWER);
	}

	/** Block state of a layout cell. */
	public static BlockState state(int cell) {
		Direction d = DIRS[Level5Layout.dirOf(cell)];
		return switch (Level5Layout.kindOf(cell)) {
			case Level5Layout.STONE -> Blocks.STONE.defaultBlockState();
			case Level5Layout.GRAVEL -> Blocks.GRAVEL.defaultBlockState();
			case Level5Layout.GRANITE -> Blocks.POLISHED_GRANITE.defaultBlockState();
			case Level5Layout.RAIL -> rail(d.getAxis());
			case Level5Layout.SLEEPER -> Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM);
			case Level5Layout.PLANK -> Blocks.DARK_OAK_PLANKS.defaultBlockState();
			case Level5Layout.BARS -> bars(d.getAxis());
			case Level5Layout.STEP -> Blocks.POLISHED_GRANITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d);
			case Level5Layout.ROOF_STEP -> Blocks.POLISHED_GRANITE_STAIRS.defaultBlockState().setValue(StairBlock.FACING, d).setValue(StairBlock.HALF, Half.TOP);
			case Level5Layout.LAMP -> ModBlocks.METRO_LAMP.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
			case Level5Layout.EXIT_LIGHT -> ModBlocks.METRO_EXIT_LIGHT.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
			case Level5Layout.STAFF_LOWER -> door(ModBlocks.STAFF_DOOR, d, false);
			case Level5Layout.STAFF_UPPER -> door(ModBlocks.STAFF_DOOR, d, true);
			case Level5Layout.FIRE_LOWER -> door(ModBlocks.FIRE_DOOR, d, false);
			case Level5Layout.FIRE_UPPER -> door(ModBlocks.FIRE_DOOR, d, true);
			case Level5Layout.ROOM_LIGHT -> ModBlocks.WHITE_ROOM_LIGHT.defaultBlockState();
			case Level5Layout.FILL_LIGHT -> Blocks.LIGHT.defaultBlockState().setValue(net.minecraft.world.level.block.LightBlock.LEVEL, 7);
			default -> Blocks.AIR.defaultBlockState();
		};
	}

	public static BlockState stateAt(Level5Layout layout, int x, int y, int z) {
		int[] col = new int[Level5Layout.TOP + 1];
		layout.column(x, z, col);
		return state(col[y]);
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		Level5Layout layout = LayoutHolder.level5();
		int baseX = chunk.getPos().getMinBlockX();
		int baseZ = chunk.getPos().getMinBlockZ();
		LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(0));
		int[] col = new int[Level5Layout.TOP + 1];
		for (int lx = 0; lx < 16; lx++) {
			for (int lz = 0; lz < 16; lz++) {
				layout.column(baseX + lx, baseZ + lz, col);
				for (int y = 0; y <= Level5Layout.TOP; y++) {
					if (Level5Layout.kindOf(col[y]) == Level5Layout.AIR) continue;
					section.setBlockState(lx, y, lz, state(col[y]), false);
				}
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return 16;
	}

	@Override
	public int getSeaLevel() {
		return 0;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types heightmapType, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		return Level5Layout.TRACK_Y;
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		int[] col = new int[Level5Layout.TOP + 1];
		LayoutHolder.level5().column(x, z, col);
		BlockState[] states = new BlockState[col.length];
		for (int y = 0; y < col.length; y++) states[y] = state(col[y]);
		return new NoiseColumn(0, states);
	}

	@Override
	public void addDebugScreenInfo(List<String> list, RandomState randomState, BlockPos blockPos, SamplerContext samplerContext) {
		list.add("Backrooms Level 5 (seed " + LayoutHolder.level5().seed() + ")");
	}
}
