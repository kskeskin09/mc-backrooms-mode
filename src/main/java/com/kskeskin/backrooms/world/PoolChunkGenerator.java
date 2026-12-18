package com.kskeskin.backrooms.world;

import java.util.Set;
import java.util.concurrent.CompletableFuture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.jspecify.annotations.Nullable;

import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.FixedBiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;

import com.kskeskin.backrooms.BackroomsMod;
import com.kskeskin.backrooms.ModBlocks;
import com.kskeskin.backrooms.block.MirrorBlock;
import com.kskeskin.backrooms.block.PoolSinkBlock;

public final class PoolChunkGenerator extends ChunkGenerator {
	public static final MapCodec<PoolChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(instance ->
			instance.group(RegistryOps.retrieveGetter(Registries.BIOME), Codec.BOOL.fieldOf("red").forGetter(g -> g.red))
					.apply(instance, PoolChunkGenerator::new));
	private final boolean red;

	public PoolChunkGenerator(HolderGetter<Biome> biomes, boolean red) {
		super(new FixedBiomeSource(biomes.getOrThrow(ResourceKey.create(Registries.BIOME, BackroomsMod.id(red ? "level7" : "level6")))));
		this.red = red;
	}

	@Override
	protected MapCodec<? extends ChunkGenerator> codec() {
		return CODEC;
	}

	private BlockState state(int x, int y, int z) {
		var cell = PoolLayout.cell(x, y, z, red);
		return switch (cell) {
			case NORTH_DOOR, SOUTH_DOOR -> Blocks.BIRCH_DOOR.defaultBlockState()
					.setValue(DoorBlock.FACING, cell == PoolLayout.Cell.NORTH_DOOR ? Direction.NORTH : Direction.SOUTH)
					.setValue(DoorBlock.HALF, y == PoolLayout.FEET ? DoubleBlockHalf.LOWER : DoubleBlockHalf.UPPER)
					// a door in the mirrored room hangs on the other side
					.setValue(DoorBlock.HINGE, PoolLayout.isTwin(z) ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
			case NORTH_SINK, SOUTH_SINK -> ModBlocks.POOL_SINK.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
					cell == PoolLayout.Cell.NORTH_SINK ? Direction.NORTH : Direction.SOUTH);
			// the mirrored sink right behind the glass: it faces away from the room, the wall face on its back
			case NORTH_SINK_BACK, SOUTH_SINK_BACK -> ModBlocks.POOL_SINK.defaultBlockState()
					.setValue(BlockStateProperties.HORIZONTAL_FACING, cell == PoolLayout.Cell.NORTH_SINK_BACK ? Direction.SOUTH : Direction.NORTH)
					.setValue(PoolSinkBlock.BACKED, true);
			case NORTH_SKIN, SOUTH_SKIN -> ModBlocks.POOL_TILE_SKIN.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING,
					cell == PoolLayout.Cell.NORTH_SKIN ? Direction.NORTH : Direction.SOUTH);
			case NORTH_MIRROR, SOUTH_MIRROR -> mirror(x, y, z, cell == PoolLayout.Cell.NORTH_MIRROR ? Direction.NORTH : Direction.SOUTH);
			case AIR -> Blocks.AIR.defaultBlockState();
			case WATER -> Blocks.WATER.defaultBlockState();
			case GLASS -> Blocks.STAINED_GLASS.pick(net.minecraft.world.item.DyeColor.LIGHT_BLUE).defaultBlockState();
			case WHITE -> Blocks.CONCRETE.white().defaultBlockState();
			case TILE -> ModBlocks.POOL_TILE.defaultBlockState();
			case MOSAIC -> ModBlocks.POOL_MOSAIC.defaultBlockState();
			case LINE -> ModBlocks.POOL_STRIPE.defaultBlockState();
			case DRAIN -> ModBlocks.POOL_DRAIN.defaultBlockState();
			case GRATE -> ModBlocks.POOL_GRATE.defaultBlockState();
			case STAIN -> ModBlocks.POOL_STAIN.defaultBlockState();
			case DARK -> ModBlocks.POOL_STAIN_DARK.defaultBlockState();
			case LIGHT -> (red ? ModBlocks.POOL_RED_LAMP : ModBlocks.POOL_LAMP).defaultBlockState();
		};
	}

	/** The glass, with its frame on the outer edges of the 4x2 sheet. */
	private BlockState mirror(int x, int y, int z, Direction facing) {
		Direction left = facing.getClockWise();
		boolean leftEnd = !isMirror(x + left.getStepX(), y, z + left.getStepZ());
		boolean rightEnd = !isMirror(x - left.getStepX(), y, z - left.getStepZ());
		return ModBlocks.MIRROR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
				.setValue(MirrorBlock.HALF, isMirror(x, y + 1, z) ? SlabType.BOTTOM : SlabType.TOP)
				.setValue(MirrorBlock.EDGE, leftEnd ? 1 : rightEnd ? 2 : 0);
	}

	private boolean isMirror(int x, int y, int z) {
		var c = PoolLayout.cell(x, y, z, red);
		return c == PoolLayout.Cell.NORTH_MIRROR || c == PoolLayout.Cell.SOUTH_MIRROR;
	}

	@Override
	public CompletableFuture<ChunkAccess> buildTerrain(ChunkAccess chunk, Blender blender, RandomState randomState, StructureManager structureManager, BiomeManager biomeManager, @Nullable WorldGenRegion carverBiomeRegion, Set<Holder<Biome>> possibleBiomes) {
		int bx = chunk.getPos().getMinBlockX(), bz = chunk.getPos().getMinBlockZ();
		for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
			for (int y = 0; y <= PoolLayout.FLOOR + PoolLayout.TOP; y++) {
				BlockState block = state(bx+x, y, bz+z);
				if (!block.isAir()) chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x, y & 15, z, block, false);
			}
		}
		return CompletableFuture.completedFuture(chunk);
	}

	@Override
	public void spawnOriginalMobs(WorldGenRegion region) {
	}

	@Override
	public int getGenDepth() {
		return PoolLayout.HEIGHT;
	}

	@Override
	public int getSeaLevel() {
		return PoolLayout.FLOOR;
	}

	@Override
	public int getMinY() {
		return 0;
	}

	@Override
	public int getBaseHeight(int x, int z, Heightmap.Types heightmapType, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		for (int y = PoolLayout.FLOOR + PoolLayout.TOP; y >= 0; y--) if (!state(x, y, z).isAir()) return y + 1;
		return 0;
	}

	@Override
	public void addDebugScreenInfo(java.util.List<String> list, RandomState state, net.minecraft.core.BlockPos pos,
			net.minecraft.world.level.levelgen.densityfunction.SamplerContext context) {
		list.add(red ? "Backrooms Level 7" : "Backrooms Level 6");
	}

	@Override
	public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor levelHeightAccessor, RandomState randomState) {
		BlockState[] states = new BlockState[PoolLayout.HEIGHT];
		for (int y = 0; y < states.length; y++) states[y] = state(x, y, z);
		return new NoiseColumn(0, states);
	}
}
