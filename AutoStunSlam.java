package com.example.stunslam;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

public class AutoStunSlam implements ClientModInitializer {
    // Settings: change these, then rebuild
    private static final double CHANCE = 0.70;     // 70% chance to stun slam
    private static final double MIN_HEIGHT = 2.5;  // blocks above the target
    private static final int DELAY_TICKS = 1;      // ticks between axe and mace (1 or 2)

    private Player target;
    private int maceSlot;
    private int ticksLeft;

    @Override
    public void onInitializeClient() {
        ClientPreAttackCallback.EVENT.register(this::onAttack);
        ClientTickEvents.START_CLIENT_TICK.register(this::onTick);
    }

    /** Returns true to cancel the normal vanilla attack. */
    private boolean onAttack(Minecraft client, LocalPlayer player, int clickCount) {
        if (target != null) return true; // combo already running
        if (clickCount == 0 || client.gameMode == null || player.isSpectator()) return false;
        if (!player.getMainHandItem().is(Items.MACE)) return false;
        if (!(client.hitResult instanceof EntityHitResult hit)) return false;
        if (!(hit.getEntity() instanceof Player enemy) || !enemy.isBlocking()) return false;
        if (player.getY() - enemy.getY() < MIN_HEIGHT) return false;
        if (player.onGround() || player.isFallFlying() || player.getDeltaMovement().y >= 0) return false;
        if (ThreadLocalRandom.current().nextDouble() >= CHANCE) return false; // 30%: normal hit

        int axeSlot = findSlot(player, stack -> stack.is(ItemTags.AXES));
        if (axeSlot < 0) return false;

        maceSlot = player.getInventory().getSelectedSlot();
        target = enemy;
        ticksLeft = DELAY_TICKS;

        // Hit 1: axe disables the shield
        player.getInventory().setSelectedSlot(axeSlot);
        client.gameMode.attack(player, enemy);
        player.swing(InteractionHand.MAIN_HAND);
        return true;
    }

    private void onTick(Minecraft client) {
        if (target == null) return;
        LocalPlayer player = client.player;
        if (player == null || client.gameMode == null) {
            target = null;
            return;
        }
        if (--ticksLeft > 0) return;

        // Hit 2: mace smash
        player.getInventory().setSelectedSlot(maceSlot);
        if (player.isAlive() && target.isAlive()
                && target.getBoundingBox().distanceToSqr(player.getEyePosition()) <= 9.0) {
            client.gameMode.attack(player, target);
            player.swing(InteractionHand.MAIN_HAND);
        }
        target = null;
    }

    private static int findSlot(LocalPlayer player, Predicate<ItemStack> wanted) {
        for (int i = 0; i < 9; i++) {
            if (wanted.test(player.getInventory().getItem(i))) return i;
        }
        return -1;
    }
}
