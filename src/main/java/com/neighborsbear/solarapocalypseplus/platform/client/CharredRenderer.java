package com.neighborsbear.solarapocalypseplus.platform.client;

import com.neighborsbear.solarapocalypseplus.SolarApocalypsePlus;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/** 좀비 모델에 차드 텍스처만 입힌다 (바닐라 허스크 렌더러와 같은 방식). */
public class CharredRenderer extends ZombieRenderer {
    private static final ResourceLocation TEXTURE = SolarApocalypsePlus.id("textures/entity/charred.png");

    public CharredRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie zombie) {
        return TEXTURE;
    }
}