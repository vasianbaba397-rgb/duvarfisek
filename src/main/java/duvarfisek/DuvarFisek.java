package duvarfisek;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.projectile.FireworkRocketEntity;
import net.minecraft.item.ElytraItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DuvarFisek implements ModInitializer {
    private static class Launch {
        int ticks = 6;
        final ItemStack rocket;
        Launch(ItemStack rocket) { this.rocket = rocket; }
    }

    private final Map<UUID, Launch> pending = new HashMap<>();

    @Override
    public void onInitialize() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            ItemStack stack = player.getStackInHand(hand);
            ItemStack chest = player.getEquippedStack(EquipmentSlot.CHEST);
            if (player.isSpectator()
                    || !stack.isOf(Items.FIREWORK_ROCKET)
                    || !hit.getSide().getAxis().isHorizontal()
                    || !chest.isOf(Items.ELYTRA)
                    || !ElytraItem.isUsable(chest)) {
                return ActionResult.PASS;
            }

            if (!player.isFallFlying()) {
                Vec3d v = player.getVelocity();
                player.setVelocity(v.x, 1.0, v.z);
            }

            if (!world.isClient && !pending.containsKey(player.getUuid())) {
                pending.put(player.getUuid(), new Launch(stack.copyWithCount(1)));
                if (!player.getAbilities().creativeMode) stack.decrement(1);
            }
            return ActionResult.success(world.isClient);
        });

        ServerTickEvents.END_SERVER_TICK.register(server ->
            pending.entrySet().removeIf(entry -> {
                Launch launch = entry.getValue();
                if (--launch.ticks > 0) return false;
                ServerPlayerEntity p = server.getPlayerManager().getPlayer(entry.getKey());
                if (p != null && p.isAlive() && !p.isOnGround()) {
                    p.startFallFlying();
                    p.getWorld().spawnEntity(new FireworkRocketEntity(p.getWorld(), launch.rocket, p));
                }
                return true;
            }));
    }
}
