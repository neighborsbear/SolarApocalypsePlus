package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.world.gen.MeteorSize;
import com.neighborsbear.solarapocalypseplus.world.gen.OldMeteorPiece;
import com.neighborsbear.solarapocalypseplus.world.gen.RecentMeteorPiece;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.HashSet;

/**
 * 메테오 나침반의 대상 찾기 (서버 스레드). 떨어진 메테오 기록과 메테오 구조물(#meteors)을 가까운 순으로 보고,
 * 생성된 메테오는 남은 이리듐 광석(#meteor/compass_targets) 중 플레이어와 가장 가까운 블록을,
 * 아직 생성되지 않은 메테오는 덩어리 중심을 고른다. 다 캔 메테오는 MeteorData 에 기록해 다음부터 건너뛴다.
 * 구조물 탐색은 바닐라 탐험가 지도(ChunkGenerator.findNearestMapStructure)와 같은 격자 고리 방식이다.
 */
public final class MeteorLocator {
    /** 한 번 찾을 때 광석을 훑는 생성된 메테오 수의 상한 (청크를 디스크에서 불러올 수 있어서) */
    private static final int MAX_SCANS = 16;

    /** @param exact true 면 실제 광석 블록, false 면 아직 생성되지 않은 메테오의 짐작 위치 */
    public record Target(BlockPos pos, boolean exact) {
    }

    private MeteorLocator() {
    }

    /** 가장 가까운 대상. 반경(청크) 안에 없으면 null. */
    public static Target find(ServerLevel level, BlockPos from, int radiusChunks) {
        MeteorData data = MeteorData.get(level);
        int[] scans = {0};
        Target best = null;
        double bestDistance = Double.MAX_VALUE;

        // 떨어진 메테오: 가까운 순으로, 남은 광석이 있는 첫 메테오
        List<MeteorData.Fallen> fallen = new ArrayList<>(data.fallen());
        fallen.sort(Comparator.comparingDouble(meteor -> meteor.pos().distSqr(from)));
        double maxDistance = (double) radiusChunks * 16;
        for (MeteorData.Fallen meteor : fallen) {
            if (meteor.pos().distSqr(from) > maxDistance * maxDistance) {
                break;
            }
            if (data.isExhausted(meteor) || scans[0] >= MAX_SCANS) {
                continue;
            }
            scans[0]++;
            BlockPos ore = nearestOre(level, meteor.pos(), meteor.size(), from);
            if (ore == null) {
                data.markExhausted(meteor);
                continue;
            }
            best = new Target(ore, true);
            bestDistance = ore.distSqr(from);
            break;
        }

        // 구조물: 배치마다 격자 고리를 넓혀 가며. 어느 고리에서 찾으면 그 고리까지만 본다 (바닐라와 같음)
        Optional<HolderSet.Named<Structure>> tag = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getTag(ModTags.METEOR_STRUCTURES);
        if (tag.isEmpty()) {
            return best;
        }
        ChunkGeneratorStructureState state = level.getChunkSource().getGeneratorState();
        Map<RandomSpreadStructurePlacement, Set<Holder<Structure>>> placements = new LinkedHashMap<>();
        for (Holder<Structure> holder : tag.get()) {
            for (StructurePlacement placement : state.getPlacementsForStructure(holder)) {
                if (placement instanceof RandomSpreadStructurePlacement spread) {
                    placements.computeIfAbsent(spread, key -> new HashSet<>()).add(holder);
                }
            }
        }
        StructureManager structures = level.structureManager();
        int cx = SectionPos.blockToSectionCoord(from.getX());
        int cz = SectionPos.blockToSectionCoord(from.getZ());
        long seed = state.getLevelSeed();
        for (int ring = 0; ring <= radiusChunks; ring++) {
            boolean found = false;
            boolean anyInRange = false;
            for (Map.Entry<RandomSpreadStructurePlacement, Set<Holder<Structure>>> entry : placements.entrySet()) {
                RandomSpreadStructurePlacement placement = entry.getKey();
                int spacing = placement.spacing();
                if (ring * spacing > radiusChunks + spacing) {
                    continue;
                }
                anyInRange = true;
                for (int dx = -ring; dx <= ring; dx++) {
                    for (int dz = -ring; dz <= ring; dz++) {
                        if (Math.abs(dx) != ring && Math.abs(dz) != ring) {
                            continue;
                        }
                        ChunkPos chunk = placement.getPotentialStructureChunk(seed, cx + spacing * dx, cz + spacing * dz);
                        for (Holder<Structure> holder : entry.getValue()) {
                            Target target = structureTarget(level, structures, data, holder.value(), placement, chunk, from, scans);
                            if (target != null) {
                                found = true;
                                double distance = target.pos().distSqr(from);
                                if (distance < bestDistance) {
                                    bestDistance = distance;
                                    best = target;
                                }
                            }
                        }
                    }
                }
            }
            if (found || !anyInRange) {
                break;
            }
        }
        return best;
    }

    /** 이 청크에서 시작하는 메테오 구조물의 대상. 없거나 다 캤으면 null. */
    private static Target structureTarget(ServerLevel level, StructureManager structures, MeteorData data,
                                          Structure structure, StructurePlacement placement, ChunkPos chunk,
                                          BlockPos from, int[] scans) {
        if (data.isStructureExhausted(chunk.toLong())) {
            return null;
        }
        StructureCheckResult check = structures.checkStructurePresence(chunk, structure, placement, false);
        if (check == StructureCheckResult.START_NOT_PRESENT) {
            return null;
        }
        ChunkAccess startChunk = level.getChunk(chunk.x, chunk.z, ChunkStatus.STRUCTURE_STARTS);
        StructureStart start = structures.getStartForStructure(SectionPos.bottomOf(startChunk), structure, startChunk);
        if (start == null || !start.isValid()) {
            return null;
        }
        for (StructurePiece piece : start.getPieces()) {
            BlockPos center;
            MeteorSize size;
            if (piece instanceof OldMeteorPiece old) {
                center = old.center();
                size = old.size();
            } else if (piece instanceof RecentMeteorPiece recent) {
                center = recent.bodyCenter();
                size = recent.size();
            } else {
                continue;
            }
            if (!generated(level, center)) {
                // 아직 블록이 놓이지 않음: 이리듐이 모이는 중심을 가리킨다
                return new Target(center, false);
            }
            if (scans[0] >= MAX_SCANS) {
                return null;
            }
            scans[0]++;
            BlockPos ore = nearestOre(level, center, size, from);
            if (ore == null) {
                data.markStructureExhausted(chunk.toLong());
                return null;
            }
            return new Target(ore, true);
        }
        return null;
    }

    /**
     * 덩어리가 다 그려졌는지. 중심 청크가 빛 단계 이상이면 둘레(±1 청크)의 장식이 끝났다
     * (덩어리는 중심 청크에서 한 청크 안에만 걸친다).
     */
    private static boolean generated(ServerLevel level, BlockPos center) {
        ChunkAccess chunk = level.getChunk(SectionPos.blockToSectionCoord(center.getX()),
                SectionPos.blockToSectionCoord(center.getZ()), ChunkStatus.STRUCTURE_STARTS);
        return chunk.getPersistedStatus().isOrAfter(ChunkStatus.LIGHT);
    }

    /** 덩어리 상자 안에서 플레이어와 가장 가까운 대상 블록. 없으면 null. */
    public static BlockPos nearestOre(ServerLevel level, BlockPos center, MeteorSize size, BlockPos from) {
        int extent = size.extent();
        Long2ObjectOpenHashMap<ChunkAccess> chunks = new Long2ObjectOpenHashMap<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (int x = -extent; x <= extent; x++) {
            for (int z = -extent; z <= extent; z++) {
                int bx = center.getX() + x;
                int bz = center.getZ() + z;
                int chunkX = SectionPos.blockToSectionCoord(bx);
                int chunkZ = SectionPos.blockToSectionCoord(bz);
                ChunkAccess chunk = chunks.computeIfAbsent(ChunkPos.asLong(chunkX, chunkZ),
                        key -> level.getChunk(chunkX, chunkZ, ChunkStatus.STRUCTURE_STARTS));
                for (int y = -extent; y <= extent; y++) {
                    pos.set(bx, center.getY() + y, bz);
                    if (level.isOutsideBuildHeight(pos)) {
                        continue;
                    }
                    if (!chunk.getBlockState(pos).is(ModTags.METEOR_COMPASS_TARGETS)) {
                        continue;
                    }
                    double distance = pos.distSqr(from);
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        best = pos.immutable();
                    }
                }
            }
        }
        return best;
    }
}
