package com.max.jetpackfix.mixin;

import dev.emi.trinkets.api.SlotReference;
import dev.emi.trinkets.api.TrinketsApi;
import net.fabricmc.fabric.api.transfer.v1.context.ContainerItemContext;
import net.fabricmc.fabric.api.transfer.v1.item.PlayerInventoryStorage;
import net.fabricmc.fabric.api.transfer.v1.item.base.SingleStackStorage;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.util.Pair;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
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
        if ((Object) this instanceof PlayerEntity player && jetpackfix$hasActiveJetpack(player)) {
            return damageMultiplier * 0.35f;
        }
        return damageMultiplier;
    }

    @Unique
    private boolean jetpackfix$hasActiveJetpack(PlayerEntity player) {
        if (jetpackfix$isJetpackActive(player.getEquippedStack(EquipmentSlot.CHEST))) {
            return true;
        }

        return TrinketsApi.getTrinketComponent(player).map(component -> {
            for (Pair<SlotReference, ItemStack> pair : component.getAllEquipped()) {
                if (jetpackfix$isJetpackActive(pair.getRight())) {
                    return true;
                }
            }
            return false;
        }).orElse(false);
    }

    @Unique
    private boolean jetpackfix$isJetpackActive(ItemStack stack) {
        if (stack.isEmpty() || !stack.hasNbt()) {
            return false;
        }
        String id = Registries.ITEM.getId(stack.getItem()).toString().toLowerCase();
        if (!id.contains("jetpack")) {
            return false;
        }
        var nbt = stack.getNbt();
        return nbt.getBoolean("Engine") || nbt.getBoolean("isActive") || nbt.getBoolean("active") || nbt.getBoolean("enabled");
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
                    String invId = Registries.ITEM.getId(invStack.getItem()).toString().toLowerCase();
                    boolean isOrbpack = invId.contains("orbpack");
                    boolean isActive = invStack.hasNbt() && invStack.getNbt().getBoolean("isActive");
                    if (invStack.isEmpty() || (!isActive && !isOrbpack)) {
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
