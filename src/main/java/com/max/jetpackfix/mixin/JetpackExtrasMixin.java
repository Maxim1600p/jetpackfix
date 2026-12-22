package com.max.jetpackfix.mixin;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import team.reborn.energy.api.EnergyStorage;
import team.reborn.energy.api.EnergyStorageUtil;

@Mixin(LivingEntity.class)
public abstract class JetpackExtrasMixin {

    @ModifyVariable(method = "handleFallDamage", at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private float jetpackfix$reduceFallDamage(float damageMultiplier) {
        if ((Object) this instanceof PlayerEntity) {
            return damageMultiplier * 0.35f;
        }
        return damageMultiplier;
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void jetpackfix$chargeTrinketJetpack(CallbackInfo ci) {
        if (!((Object) this instanceof PlayerEntity player) || player.getWorld().isClient) {
            return;
        }

        TrinketsApi.getTrinketComponent(player).ifPresent(component -> {
            for (Pair<SlotReference, ItemStack> pair : component.getAllEquipped()) {
                SlotReference ref = pair.getLeft();
                ItemStack trinketStack = pair.getRight();
                if (trinketStack.isEmpty()) continue;

                SingleStackStorage trinketSlot = new SingleStackStorage() {
                    @Override
                    protected ItemStack getStack() {
                        return ref.inventory().getStack(ref.index());
                    }

                    @Override
                    protected void setStack(ItemStack stack) {
                        ref.inventory().setStack(ref.index(), stack);
                    }
                };

                EnergyStorage target = EnergyStorage.ITEM.find(trinketStack, ContainerItemContext.ofSingleSlot(trinketSlot));
                if (target == null || !target.supportsInsertion()) continue;

                PlayerInventoryStorage invStorage = PlayerInventoryStorage.of(player);
                for (int i = 0; i < player.getInventory().size(); i++) {
                    ItemStack invStack = player.getInventory().getStack(i);
                    if (invStack.isEmpty() || !invStack.hasNbt() || !invStack.getNbt().getBoolean("isActive")) {
                        continue;
                    }

                    EnergyStorage source = EnergyStorage.ITEM.find(invStack, ContainerItemContext.ofPlayerSlot(player, invStorage.getSlot(i)));
                    if (source != null && source.supportsExtraction()) {
                        EnergyStorageUtil.move(source, target, Long.MAX_VALUE, null);
                    }
                }
            }
        });
    }
}
