package com.neighborsbear.solarapocalypseplus.world.block;

import com.neighborsbear.solarapocalypseplus.core.Stage;
import com.neighborsbear.solarapocalypseplus.world.Apocalypse;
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
 * 모든 단계에서 무작위 틱마다 단계별 확률로 옆 빈칸에 불이 붙는다 (비 맞는 곳, 물에 잠긴 잎 제외).
 * 지붕 아래·지하의 시든 잎도 해당된다. 복원 상태면 유예 단계 값을 쓴다.
 */
public class WitheredLeavesBlock extends LeavesBlock {
    /** 단계별 발화 확률 기본값: 유예, 1, 2, 3, 4, 라스트, 종말 */
    public static final double[] DEFAULT_IGNITION_CHANCE = {0.0005, 0.0005, 0.001, 0.002, 0.005, 0.01, 0.02};
    public static final int DEFAULT_BURN_TIME = 100;

    private static volatile double[] ignitionChance = DEFAULT_IGNITION_CHANCE.clone();
    private static volatile int burnTime = DEFAULT_BURN_TIME;

    /** 설정 적용 시 호출. */
    public static void configure(double[] stageChance, int fuelTicks) {
        ignitionChance = stageChance.clone();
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
        Stage stage = Apocalypse.generationStage();
        double chance = ignitionChance[stage == null ? 0 : stage.ordinal()];
        if (random.nextDouble() >= chance || !level.getBlockState(pos).is(this)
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