package dev.errnicraft.levelz_refabricated.compat;

import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.spell_engine.api.spell.event.SpellEvents;
import net.spell_engine.internals.casting.SpellCast;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpellEngineCompat {

    private static final long MESSAGE_COOLDOWN_MS = 1000L;

    private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

    private SpellEngineCompat() {
    }

    public static void init() {
        SpellEvents.CASTING_ATTEMPT.PRE.register(args -> {
            Player player = args.caster();
            ItemStack stack = args.itemStack();
            if (player == null || stack == null || stack.isEmpty() || player.isCreative()) {
                return null;
            }

            LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
            if (levelManager == null || levelManager.hasRequiredItemLevel(stack.getItem())) {
                return null;
            }

            showLockedMessage(player, stack);
            return SpellCast.Attempt.none();
        });
    }

    private static void showLockedMessage(Player player, ItemStack stack) {
        long now = System.currentTimeMillis();
        Long last = LAST_MESSAGE.get(player.getUUID());
        if (last != null && now - last < MESSAGE_COOLDOWN_MS) {
            return;
        }
        LAST_MESSAGE.put(player.getUUID(), now);

        player.sendOverlayMessage(
                Component.translatable("text.levelz.restriction", stack.getHoverName())
                        .withStyle(ChatFormatting.RED));
    }
}
