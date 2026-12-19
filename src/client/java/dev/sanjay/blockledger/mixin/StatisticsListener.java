package dev.sanjay.blockledger.mixin;

import dev.sanjay.blockledger.BlockLedger;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAwardStatsPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPacketListener.class)
public abstract class StatisticsListener {
    @Inject(method = "handleAwardStats", at = @At("RETURN"))
    private void blockledger$afterVanilla(ClientboundAwardStatsPacket packet, CallbackInfo callback) {
        BlockLedger.receive((ClientPacketListener) (Object) this, packet);
    }
}
