package com.neighborsbear.solarapocalypseplus.world.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * 시든 잎: 통과할 수 있고 불이 아주 잘 붙는다.
 * 기본 상태를 persistent=true 로 두어, 규칙으로 바뀐 뒤 저절로 사라지지(잎 소멸) 않게 한다.
 * 단계와 상관없이 무작위 틱마다 낮은 확률로 옆 빈칸에 불이 붙는다 (비 맞는 곳, 물에 잠긴 잎 제외).
 */
public class WitheredLeavesBlock extends LeavesBlock {
    public static final double DEFAULT_IGNITION_CHANCE = 0.0005;
    public static final int DEFAULT_BURN_TIME = 100;

    private static volatile double ignitionChance = DEFAULT_IGNITION_CHANCE;
    private static volatile int burnTime = DEFAULT_BURN_TIME;

    /** 설정 적용 시 호출. */
    public static void configure(double chance, int fuelTicks) {
        ignitionChance = chance;
        burnTime = fuelTicks;
    }

    /** 화로 연료 시간 (틱). 0 = 연료 아님. */
    public static int burnTime() {
        return burnTime;
    }

    public WitheredLeavesBlock() {
        super(Properties.of()
                .mapColor(MapColor.COLOR_BROWN)
                .strength(0.2F)
                .sound(SoundType.GRASS)
                .noCollission()
                .noOcclusion()
                .ignitedByLava()
                .isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false));
        registerDefaultState(stateDefinition.any()
                .setValue(DISTANCE, 7)
                .setValue(PERSISTENT, true)
                .setValue(WATERLOGGED, false));
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        super.randomTick(state, level, pos, random);
        if (random.nextDouble() >= ignitionChance || !level.getBlockState(pos).is(this)
                || state.getValue(WATERLOGGED)
                || !level.getGameRules().getBoolean(GameRules.RULE_DOFIRETICK)) {
            return;
        }
        BlockPos firePos = pos.relative(Direction.getRandom(random));
        if (!level.isEmptyBlock(firePos) || level.isRainingAt(firePos)) {
            return;
        }
        BlockState fire = BaseFireBlock.getState(level, firePos);
        if (fire.canSurvive(level, firePos)) {
            level.setBlockAndUpdate(firePos, fire);
        }
    }

    @Override
    public int getFlammability(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 100;
    }

    @Override
    public int getFireSpreadSpeed(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return 60;
    }
}