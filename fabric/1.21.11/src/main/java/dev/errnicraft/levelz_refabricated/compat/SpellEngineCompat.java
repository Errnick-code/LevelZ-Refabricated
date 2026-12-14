package dev.errnicraft.levelz_refabricated.compat;

import dev.errnicraft.levelz_refabricated.LevelZRefabricated;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SpellEngineCompat {

    private static final long MESSAGE_COOLDOWN_MS = 1000L;

    private static final Map<UUID, Long> LAST_MESSAGE = new ConcurrentHashMap<>();

    private SpellEngineCompat() {
    }

    public static void init() {
        try {
            Class<?> spellEventsClass = Class.forName("net.spell_engine.api.spell.event.SpellEvents");
            Object stagedEvent = spellEventsClass.getField("CASTING_ATTEMPT").get(null);
            Object preEvent = stagedEvent.getClass().getField("PRE").get(stagedEvent);

            Class<?> listenerType = Class.forName("net.spell_engine.api.spell.event.SpellEvents$CastingAttemptEvent");
            Class<?> argsType = Class.forName("net.spell_engine.api.spell.event.SpellEvents$CastingAttemptEvent$Args");
            Class<?> attemptType = Class.forName("net.spell_engine.internals.casting.SpellCast$Attempt");

            Method casterGetter = argsType.getMethod("caster");
            Method itemStackGetter = argsType.getMethod("itemStack");
            Method noneFactory = attemptType.getMethod("none");

            InvocationHandler handler = (proxy, method, args) -> {
                if (method.getDeclaringClass() == Object.class) {
                    return switch (method.getName()) {
                        case "toString" -> "levelz-spellengine-compat";
                        case "hashCode" -> System.identityHashCode(proxy);
                        case "equals" -> proxy == args[0];
                        default -> null;
                    };
                }
                if (!method.getName().equals("onCastingAttempt") || args == null || args.length != 1) {
                    return null;
                }
                try {
                    Object attemptArgs = args[0];
                    Player player = (Player) casterGetter.invoke(attemptArgs);
                    ItemStack stack = (ItemStack) itemStackGetter.invoke(attemptArgs);
                    if (player == null || stack == null || stack.isEmpty() || player.isCreative()) {
                        return null;
                    }

                    LevelManager levelManager = ((LevelManagerAccess) player).getLevelManager();
                    if (levelManager == null || levelManager.hasRequiredItemLevel(stack.getItem())) {
                        return null;
                    }

                    showLockedMessage(player, stack);
                    return noneFactory.invoke(null);
                } catch (Throwable throwable) {
                    LevelZRefabricated.LOGGER.error("[LevelZ] Spell Engine cast guard failed", throwable);
                    return null;
                }
            };

            Object listener = Proxy.newProxyInstance(
                    SpellEngineCompat.class.getClassLoader(),
                    new Class<?>[]{listenerType},
                    handler);

            preEvent.getClass().getMethod("register", Object.class).invoke(preEvent, listener);
            LevelZRefabricated.LOGGER.info("[LevelZ] Spell Engine compatibility enabled (casting attempt guard).");
        } catch (Throwable throwable) {
            LevelZRefabricated.LOGGER.error("[LevelZ] Failed to enable Spell Engine compatibility", throwable);
        }
    }

    private static void showLockedMessage(Player player, ItemStack stack) {
        long now = System.currentTimeMillis();
        Long last = LAST_MESSAGE.get(player.getUUID());
        if (last != null && now - last < MESSAGE_COOLDOWN_MS) {
            return;
        }
        LAST_MESSAGE.put(player.getUUID(), now);

        player.displayClientMessage(
                Component.translatable("text.levelz.restriction", stack.getHoverName())
                        .withStyle(ChatFormatting.RED),
                true);
    }
}
