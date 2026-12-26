package com.neighborsbear.solarapocalypseplus.world;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * 뜨거운 블록(#heat/scorching, 기본 메테오 블록): 마그마 블록과 달리 웅크려도 소용없고,
 * 가까이 있기만 해도 피해(화염 저항·불에 강한 몹은 면제)를 입는다. 서버 스레드에서만.
 * 바닐라 hot_floor는 1.21부터 차가운 걸음 부츠가 막으므로, 밟지 않아도 뜨거운 이 피해는 따로 둔다.
 */
public final class MeteorHeat {
    /** 검사 간격 (틱). 바닐라 피해 무적 시간(10틱)과 같다. */
    public static final int PERIOD = 10;
    private static final ResourceKey<DamageType> SCORCHING =
            ResourceKey.create(Registries.DAMAGE_TYPE, SolarApocalypsePlus.id("scorching"));

    private static volatile float damage = 1.0f;
    private static volatile int range = 1;

    private MeteorHeat() {
    }

    public static void configure(double newDamage, int newRange) {
        damage = (float) newDamage;
        range = newRange;
    }

    public static void tick(LivingEntity entity) {
        if (damage <= 0 || entity.fireImmune()
                || (entity instanceof Player player && (player.isCreative() || player.isSpectator()))) {
            return;
        }
        Level level = entity.level();
        AABB box = entity.getBoundingBox().inflate(range);
        // 닿기만 하는 경우(범위 0)에도 밟고 선 블록은 포함
        BlockPos min = BlockPos.containing(box.minX, box.minY - (range == 0 ? 0.01 : 0.0), box.minZ);
        BlockPos max = BlockPos.containing(box.maxX, box.maxY, box.maxZ);
        for (BlockPos pos : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(pos).is(ModTags.SCORCHING)) {
                entity.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                        .getHolderOrThrow(SCORCHING)), damage);
                return;
            }
        }
    }
}
