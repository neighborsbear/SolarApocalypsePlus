package com.neighborsbear.solarapocalypseplus.platform.mixin;

import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.PostPass;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.List;

/** PostChain 의 단계 목록 (1.20.1 에는 셰이더 값을 넣는 공개 함수가 없다). 아지랑이가 단계마다 값을 넣는다. 클라이언트 전용. */
@Mixin(PostChain.class)
public interface PostChainAccessor {

    @Accessor("passes")
    List<PostPass> solarapocalypseplus$passes();
}
