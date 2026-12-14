package dev.errnicraft.levelz_refabricated.init;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.server.level.ServerPlayer;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.access.PlayerDropAccess;
import dev.errnicraft.levelz_refabricated.access.ServerPlayerSyncAccess;
import dev.errnicraft.levelz_refabricated.config.LevelZRefabricatedConfig;
import dev.errnicraft.levelz_refabricated.data.LevelDataLoader;
import dev.errnicraft.levelz_refabricated.data.LockedRestrictionStore;
import dev.errnicraft.levelz_refabricated.data.DatapackErrors;
import dev.errnicraft.levelz_refabricated.editor.RestrictionEditor;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import dev.errnicraft.levelz_refabricated.level.Skill;
import dev.errnicraft.levelz_refabricated.util.LevelHelper;
import dev.errnicraft.levelz_refabricated.util.PacketHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.StringUtils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

public class CommandInit {

    private static final SuggestionProvider<CommandSourceStack> SKILLS_SUGGESTION_PROVIDER = (context, builder) -> SharedSuggestionProvider.suggest(
            LevelManager.SKILLS.values().stream().map(Skill::getKey), builder);

    private static final SuggestionProvider<CommandSourceStack> ITEM_TARGET_SUGGESTION_PROVIDER = (context, builder) -> {
        builder.suggest("hand");
        return SharedSuggestionProvider.suggest(BuiltInRegistries.ITEM.keySet().stream().map(Identifier::toString), builder);
    };

    private static final SuggestionProvider<CommandSourceStack> BLOCK_ID_SUGGESTION_PROVIDER = (context, builder) -> SharedSuggestionProvider.suggest(
            BuiltInRegistries.BLOCK.keySet().stream().map(Identifier::toString), builder);

    private static final SuggestionProvider<CommandSourceStack> ENTITY_ID_SUGGESTION_PROVIDER = (context, builder) -> SharedSuggestionProvider.suggest(
            BuiltInRegistries.ENTITY_TYPE.keySet().stream().map(Identifier::toString), builder);

    private static final SuggestionProvider<CommandSourceStack> LOCK_TYPE_SUGGESTION_PROVIDER = (context, builder) -> SharedSuggestionProvider.suggest(
            Stream.of("block", "mine", "use", "enchant", "craft"), builder);

    private static final SuggestionProvider<CommandSourceStack> BLOCK_SUB_TYPE_SUGGESTION_PROVIDER = (context, builder) -> SharedSuggestionProvider.suggest(
            Stream.of("mine", "use"), builder);

    private static final SuggestionProvider<CommandSourceStack> LOCK_SKILL_SUGGESTION_PROVIDER = (context, builder) -> {
        builder.suggest("level");
        return SharedSuggestionProvider.suggest(LevelManager.SKILLS.values().stream().map(Skill::getKey), builder);
    };

    public static void init() {
        CommandRegistrationCallback.EVENT.register((dispatcher, dedicated, environment) -> {

            dispatcher.register((Commands.literal("level")
                    .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
            ).then(Commands.argument("targets", EntityArgument.players())

                    .then(Commands.literal("add").then(Commands.literal("level").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "level",
                                IntegerArgumentType.getInteger(commandContext, "level"), 0);
                    }))).then(Commands.literal("points").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "points",
                                IntegerArgumentType.getInteger(commandContext, "level"), 0);
                    }))).then(Commands.argument("skillKey", StringArgumentType.word()).suggests(SKILLS_SUGGESTION_PROVIDER).then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), StringArgumentType.getString(commandContext, "skillKey"),
                                IntegerArgumentType.getInteger(commandContext, "level"), 0);
                    }))).then(Commands.literal("experience").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "experience",
                                IntegerArgumentType.getInteger(commandContext, "level"), 0);
                    }))))

                    .then(Commands.literal("remove").then(Commands.literal("level").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "level",
                                IntegerArgumentType.getInteger(commandContext, "level"), 1);
                    }))).then(Commands.literal("points").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "points",
                                IntegerArgumentType.getInteger(commandContext, "level"), 1);
                    }))).then(Commands.argument("skillKey", StringArgumentType.word()).suggests(SKILLS_SUGGESTION_PROVIDER).then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), StringArgumentType.getString(commandContext, "skillKey"),
                                IntegerArgumentType.getInteger(commandContext, "level"), 1);
                    }))).then(Commands.literal("experience").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "experience",
                                IntegerArgumentType.getInteger(commandContext, "level"), 1);
                    }))))

                    .then(Commands.literal("set").then(Commands.literal("level").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "level",
                                IntegerArgumentType.getInteger(commandContext, "level"), 2);
                    }))).then(Commands.literal("points").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "points",
                                IntegerArgumentType.getInteger(commandContext, "level"), 2);
                    }))).then(Commands.argument("skillKey", StringArgumentType.word()).suggests(SKILLS_SUGGESTION_PROVIDER).then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), StringArgumentType.getString(commandContext, "skillKey"),
                                IntegerArgumentType.getInteger(commandContext, "level"), 2);
                    }))).then(Commands.literal("experience").then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "experience",
                                IntegerArgumentType.getInteger(commandContext, "level"), 2);
                    }))))

                    .then(Commands.literal("get").then(Commands.literal("level").executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "level", 0, 3);
                    })).then(Commands.literal("all").executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "all", 0, 3);
                    })).then(Commands.literal("points").executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "points", 0, 3);
                    })).then(Commands.argument("skillKey", StringArgumentType.word()).suggests(SKILLS_SUGGESTION_PROVIDER).executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), StringArgumentType.getString(commandContext, "skillKey"), 0, 3);
                    })).then(Commands.literal("experience").executes((commandContext) -> {
                        return executeSkillCommand(commandContext.getSource(), EntityArgument.getPlayers(commandContext, "targets"), "experience", 0, 3);
                    })))));

            dispatcher.register(Commands.literal("levelz")
                    .then(Commands.literal("chunk").executes((commandContext) -> {
                        return executeChunkStatusCommand(commandContext.getSource());
                    }))
                    .then(Commands.literal("editor")
                            .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes((commandContext) -> {
                                return executeEditorCommand(commandContext.getSource());
                            }))
                    .then(Commands.literal("restrictions")
                            .then(Commands.literal("reload")
                                    .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes((commandContext) -> {
                                        return executeRestrictionsReloadCommand(commandContext.getSource());
                                    })))
                    .then(Commands.literal("reload")
                            .requires(Commands.hasPermission(Commands.LEVEL_ADMINS)).executes((commandContext) -> {
                                return executeReloadCommand(commandContext.getSource());
                            }))
                    .then(Commands.literal("recalc")
                            .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                            .executes((commandContext) -> {
                                return executeRecalcCommand(commandContext.getSource(),
                                        commandContext.getSource().getServer().getPlayerList().getPlayers());
                            })
                            .then(Commands.argument("targets", EntityArgument.players()).executes((commandContext) -> {
                                return executeRecalcCommand(commandContext.getSource(),
                                        EntityArgument.getPlayers(commandContext, "targets"));
                            })))
                    .then(Commands.literal("lock")
                            .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                            .then(Commands.literal("vault")
                                    .then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                            .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                return executeLockVaultCommand(commandContext.getSource(),
                                                        StringArgumentType.getString(commandContext, "skillKey"),
                                                        IntegerArgumentType.getInteger(commandContext, "level"));
                                            }))))
                            .then(Commands.literal("block")
                                    .then(Commands.argument("blockType", StringArgumentType.word()).suggests(BLOCK_SUB_TYPE_SUGGESTION_PROVIDER)
                                            .then(Commands.argument("blockId", IdentifierArgument.id()).suggests(BLOCK_ID_SUGGESTION_PROVIDER)
                                                    .then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                                            .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                                return executeLockBlockIdCommand(commandContext.getSource(),
                                                                        IdentifierArgument.getId(commandContext, "blockId"),
                                                                        StringArgumentType.getString(commandContext, "blockType"),
                                                                        StringArgumentType.getString(commandContext, "skillKey"),
                                                                        IntegerArgumentType.getInteger(commandContext, "level"));
                                                            }))))
                                            .then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                                    .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                        return executeLockBlockCommand(commandContext.getSource(),
                                                                StringArgumentType.getString(commandContext, "blockType"),
                                                                StringArgumentType.getString(commandContext, "skillKey"),
                                                                IntegerArgumentType.getInteger(commandContext, "level"));
                                                    })))))
                            .then(Commands.literal("entity")
                                    .then(Commands.argument("entityId", IdentifierArgument.id()).suggests(ENTITY_ID_SUGGESTION_PROVIDER)
                                            .then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                                    .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                        return executeLockEntityIdCommand(commandContext.getSource(),
                                                                IdentifierArgument.getId(commandContext, "entityId"),
                                                                StringArgumentType.getString(commandContext, "skillKey"),
                                                                IntegerArgumentType.getInteger(commandContext, "level"));
                                                    }))))
                                    .then(Commands.argument("entity", EntityArgument.entity())
                                            .then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                                    .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                        return executeLockEntityCommand(commandContext.getSource(),
                                                                EntityArgument.getEntity(commandContext, "entity"),
                                                                StringArgumentType.getString(commandContext, "skillKey"),
                                                                IntegerArgumentType.getInteger(commandContext, "level"));
                                                    })))))
                            .then(Commands.argument("target", IdentifierArgument.id()).suggests(ITEM_TARGET_SUGGESTION_PROVIDER)
                                    .then(Commands.argument("type", StringArgumentType.word()).suggests(LOCK_TYPE_SUGGESTION_PROVIDER)
.then(Commands.argument("skillKey", StringArgumentType.word()).suggests(LOCK_SKILL_SUGGESTION_PROVIDER)
                                    .then(Commands.argument("level", IntegerArgumentType.integer()).executes((commandContext) -> {
                                                        return executeLockCommand(commandContext.getSource(),
                                                                IdentifierArgument.getId(commandContext, "target").toString(),
                                                                StringArgumentType.getString(commandContext, "type"),
                                                                StringArgumentType.getString(commandContext, "skillKey"),
                                                                IntegerArgumentType.getInteger(commandContext, "level"));
                                                    }))))))
                    .then(Commands.literal("unlock")
                            .requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                            .then(Commands.literal("vault")
                                    .executes((commandContext) -> {
                                        return executeUnlockVaultCommand(commandContext.getSource());
                                    }))
                            .then(Commands.literal("block")
                                    .then(Commands.argument("blockType", StringArgumentType.word()).suggests(BLOCK_SUB_TYPE_SUGGESTION_PROVIDER)
                                            .then(Commands.argument("blockId", IdentifierArgument.id()).suggests(BLOCK_ID_SUGGESTION_PROVIDER)
                                                    .executes((commandContext) -> {
                                                        return executeUnlockBlockIdCommand(commandContext.getSource(),
                                                                IdentifierArgument.getId(commandContext, "blockId"),
                                                                StringArgumentType.getString(commandContext, "blockType"));
                                                    }))
                                            .executes((commandContext) -> {
                                                return executeUnlockBlockCommand(commandContext.getSource(),
                                                        StringArgumentType.getString(commandContext, "blockType"));
                                            })))
                            .then(Commands.literal("entity")
                                    .then(Commands.argument("entityId", IdentifierArgument.id()).suggests(ENTITY_ID_SUGGESTION_PROVIDER)
                                            .executes((commandContext) -> {
                                                return executeUnlockEntityIdCommand(commandContext.getSource(),
                                                        IdentifierArgument.getId(commandContext, "entityId"));
                                            }))
                                    .then(Commands.argument("entity", EntityArgument.entity())
                                            .executes((commandContext) -> {
                                                return executeUnlockEntityCommand(commandContext.getSource(),
                                                        EntityArgument.getEntity(commandContext, "entity"));
                                            })))
                            .then(Commands.argument("target", IdentifierArgument.id()).suggests(ITEM_TARGET_SUGGESTION_PROVIDER)
                                    .then(Commands.argument("type", StringArgumentType.word()).suggests(LOCK_TYPE_SUGGESTION_PROVIDER)
                                            .executes((commandContext) -> {
                                                return executeUnlockCommand(commandContext.getSource(),
                                                        IdentifierArgument.getId(commandContext, "target").toString(),
                                                        StringArgumentType.getString(commandContext, "type"));
                                            })))));
        });
    }

    private static int executeEditorCommand(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.translatable("commands.level.chunk.playerOnly"));
            return 0;
        }
        RestrictionEditor.sendEditorData(player, true);
        return 1;
    }

    private static int executeRestrictionsReloadCommand(CommandSourceStack source) {
        LevelDataLoader.reloadRestrictions(source.getServer());
        source.sendSuccess(() -> Component.translatable("commands.levelz.restrictions.reloaded", DatapackErrors.getErrors().size()), true);
        return 1;
    }

    private static int executeChunkStatusCommand(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.translatable("commands.level.chunk.playerOnly"));
            return 0;
        }

        long[] status = ((PlayerDropAccess) player)
                .getChunkKillStatus(player.level().getChunk(player.blockPosition()));

        long killCount = status[0];
        long limit = status[1];
        long secondsUntilDecay = status[2];
        long decayAmount = status[3];

        if (limit <= 0) {
            source.sendSuccess(() -> Component.translatable("commands.level.chunk.disabled"), false);
            return 1;
        }

        source.sendSuccess(() -> Component.translatable("commands.level.chunk.status", killCount, limit), false);

        if (killCount <= 0) {
            source.sendSuccess(() -> Component.translatable("commands.level.chunk.clear"), false);
        } else if (secondsUntilDecay < 0) {
            source.sendSuccess(() -> Component.translatable("commands.level.chunk.noDecay"), false);
        } else {
            source.sendSuccess(() -> Component.translatable("commands.level.chunk.decayIn", secondsUntilDecay, decayAmount), false);
        }

        return 1;
    }

    private static int executeSkillCommand(CommandSourceStack source, Collection<ServerPlayer> targets, String skillKey, int i, int reference) {

        for (ServerPlayer serverPlayerEntity : targets) {
            LevelManager levelManager = ((LevelManagerAccess) serverPlayerEntity).getLevelManager();
            if (skillKey.equals("experience")) {
                if (reference == 0) {
                    ((ServerPlayerSyncAccess) serverPlayerEntity).addLevelExperience(i);
                } else if (reference == 1) {
                    int currentXP = (int) (levelManager.getLevelProgress() * levelManager.getNextLevelExperience());
                    float oldProgress = levelManager.getLevelProgress();
                    levelManager.setLevelProgress(currentXP - i > 0 ? (float) (currentXP - 1) / (float) levelManager.getNextLevelExperience() : 0.0F);
                    levelManager.setTotalLevelExperience(currentXP - i > 0 ? levelManager.getTotalLevelExperience() - i
                            : levelManager.getTotalLevelExperience() - (int) (oldProgress * levelManager.getNextLevelExperience()));
                } else if (reference == 2) {
                    float oldProgress = levelManager.getLevelProgress();
                    levelManager.setLevelProgress(i >= levelManager.getNextLevelExperience() ? 1.0F : (float) i / levelManager.getNextLevelExperience());
                    levelManager.setTotalLevelExperience((int) (levelManager.getTotalLevelExperience() - oldProgress * levelManager.getNextLevelExperience()
                            + levelManager.getLevelProgress() * levelManager.getNextLevelExperience()));
                } else if (reference == 3) {
                    source.sendSuccess(() -> Component.translatable("commands.level.printProgress", serverPlayerEntity.getDisplayName(),
                            (int) (levelManager.getLevelProgress() * levelManager.getNextLevelExperience()), levelManager.getNextLevelExperience()), true);
                }
            } else {
                Skill skill = null;
                int playerSkillLevel = 0;
                if (skillKey.equals("points")) {
                    playerSkillLevel = levelManager.getSkillPoints();
                } else if (skillKey.equals("level")) {
                    playerSkillLevel = levelManager.getOverallLevel();
                } else if (!skillKey.equals("all")) {
                    for (Skill overallSkill : LevelManager.SKILLS.values()) {
                        if (overallSkill.getKey().equals(skillKey)) {
                            playerSkillLevel = levelManager.getSkillLevel(overallSkill.getId());
                            skill = overallSkill;
                            break;
                        }
                    }
                    if (skill == null) {
                        source.sendSuccess(() -> Component.translatable("commands.level.failed"), false);
                        return 0;
                    }
                }
                if (reference == 0) {
                    playerSkillLevel += i;
                } else if (reference == 1) {
                    playerSkillLevel = Math.max(playerSkillLevel - i, 0);
                } else if (reference == 2) {
                    playerSkillLevel = i;
                } else if (reference == 3) {
                    if (skillKey.equals("all")) {
                        source.sendSuccess(() -> Component.translatable("commands.level.printAllHeader", serverPlayerEntity.getDisplayName()), true);
                        source.sendSuccess(() -> Component.translatable("commands.level.printLevel", serverPlayerEntity.getDisplayName(),
                                "Level:", levelManager.getOverallLevel()), true);
                        source.sendSuccess(() -> Component.translatable("commands.level.printProgress", serverPlayerEntity.getDisplayName(),
                                (int) (levelManager.getLevelProgress() * levelManager.getNextLevelExperience()), levelManager.getNextLevelExperience()), true);
                        source.sendSuccess(() -> Component.translatable("commands.level.printLevel", serverPlayerEntity.getDisplayName(),
                                "Points:", levelManager.getSkillPoints()), true);
                        for (Skill overallSkill : LevelManager.SKILLS.values()) {
                            final String finalSkill = overallSkill.getKey();
                            final int skillLevel = levelManager.getSkillLevel(overallSkill.getId());
                            final int skillMaxLevel = overallSkill.getMaxLevel();
                            source.sendSuccess(() -> Component.translatable("commands.level.printSkillOf", serverPlayerEntity.getDisplayName(),
                                    StringUtils.capitalize(finalSkill) + " Level:", skillLevel, skillMaxLevel), true);
                        }
                    } else {
                        final String finalSkill = skillKey;
                        final int finalPlayerSkillLevel = playerSkillLevel;
                        source.sendSuccess(() -> Component.translatable("commands.level.printLevel", serverPlayerEntity.getDisplayName(),
                                StringUtils.capitalize(finalSkill) + (finalSkill.equals("level") || finalSkill.equals("points") ? ":" : " Level:"), finalPlayerSkillLevel), true);
                    }
                    continue;
                }
                if (skillKey.equals("points")) {
                    levelManager.setSkillPoints(playerSkillLevel);
                } else if (skillKey.equals("level")) {
                    levelManager.setOverallLevel(playerSkillLevel);
                    final int level = playerSkillLevel;
                    serverPlayerEntity.level().getScoreboard().forAllObjectives(CriteriaInit.LEVELZ, serverPlayerEntity, score -> score.set(level));
                    Objects.requireNonNull(serverPlayerEntity.level().getServer()).getPlayerList().broadcastAll(new ClientboundPlayerInfoUpdatePacket(ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE, serverPlayerEntity));
                } else {
                    levelManager.setSkillLevel(skill.getId(), playerSkillLevel);
                    if (!skill.getAttributes().isEmpty()) {
                        LevelHelper.updateSkill(serverPlayerEntity, skill);
                    }
                }
            }
            PacketHelper.updateLevels(serverPlayerEntity);
            PacketHelper.updatePlayerSkills(serverPlayerEntity, null);
            levelManager.syncFlightAbility();

            if (reference != 3) {
                source.sendSuccess(() -> Component.translatable("commands.level.changed", serverPlayerEntity.getDisplayName()), true);
            }
        }

        return targets.size();
    }

    private static int executeRecalcCommand(CommandSourceStack source, Collection<ServerPlayer> targets) {
        for (ServerPlayer serverPlayerEntity : targets) {
            LevelManager levelManager = ((LevelManagerAccess) serverPlayerEntity).getLevelManager();
            LevelManager.RecalcResult result = levelManager.recalculateFromTotalExperience();
            levelManager.setLevelCurveSignature(LevelManager.currentCurveSignature());

            for (Skill skill : LevelManager.SKILLS.values()) {
                LevelHelper.updateSkill(serverPlayerEntity, skill);
            }
            serverPlayerEntity.connection.send(new ClientboundUpdateAttributesPacket(
                    serverPlayerEntity.getId(),
                    new ArrayList<>(serverPlayerEntity.getAttributes().getSyncableAttributes())
            ));
            serverPlayerEntity.setHealth(serverPlayerEntity.getHealth());

            PacketHelper.updateLevels(serverPlayerEntity);
            PacketHelper.updatePlayerSkills(serverPlayerEntity, null);
            levelManager.syncFlightAbility();
            PacketHelper.broadcastPlayerLevels(source.getServer());

            final LevelManager.RecalcResult finalResult = result;
            source.sendSuccess(() -> Component.translatable("commands.level.recalc.done",
                    serverPlayerEntity.getDisplayName(), finalResult.oldLevel(), finalResult.newLevel(),
                    finalResult.oldPoints(), finalResult.newPoints(), finalResult.pointsRemovedFromSkills()), true);
        }
        return targets.size();
    }

    private static int executeReloadCommand(CommandSourceStack source) {
        if (ConfigInit.CONFIG.dataMode != LevelZRefabricatedConfig.DataMode.CUSTOM) {
            source.sendFailure(Component.translatable("commands.level.reload.customOnly"));
            return 0;
        }
        MinecraftServer server = source.getServer();
        reloadData(server);
        for (ServerPlayer serverPlayer : server.getPlayerList().getPlayers()) {
            PacketHelper.updateSkills(serverPlayer);
            PacketHelper.updatePlayerSkills(serverPlayer, null);
            PacketHelper.updateRestrictions(serverPlayer);
        }
        source.sendSuccess(() -> Component.translatable("commands.level.reload.success"), true);
        return 1;
    }

    private static int executeLockVaultCommand(CommandSourceStack source, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        ServerPlayer player = getLookPlayer(source);
        if (player == null) {
            return 0;
        }
        BlockHitResult hit = playerLookAt(player);
        if (hit == null) {
            source.sendFailure(Component.translatable("commands.level.lock.noLookBlock"));
            return 0;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(hit.getBlockPos());
        if (!(blockEntity instanceof Container container)) {
            source.sendFailure(Component.translatable("commands.level.lock.notVault"));
            return 0;
        }
        Set<String> itemIds = new LinkedHashSet<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                itemIds.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
        if (itemIds.isEmpty()) {
            source.sendFailure(Component.translatable("commands.level.lock.emptyVault"));
            return 0;
        }
        int added = 0;
        for (String itemId : itemIds) {
            LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(itemId, "use", skillKey, level, null);
            if (result != LockedRestrictionStore.LockResult.EXISTING) {
                added++;
            }
        }
        reloadAndSync(source);
        final int finalAdded = added;
        final int finalTotal = itemIds.size();
        source.sendSuccess(() -> Component.translatable("commands.level.lock.vaultAdded", finalAdded, finalTotal, skillKey, level), true);
        return 1;
    }

    private static int executeLockBlockCommand(CommandSourceStack source, String blockType, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        ServerPlayer player = getLookPlayer(source);
        if (player == null) {
            return 0;
        }
        BlockHitResult hit = playerLookAt(player);
        if (hit == null) {
            source.sendFailure(Component.translatable("commands.level.lock.noLookBlock"));
            return 0;
        }
        Block block = player.level().getBlockState(hit.getBlockPos()).getBlock();
        Identifier blockId = LevelManager.resolveRestrictionBlockId(block);
        String type = blockType.equals("mine") ? "mine" : "block";
        LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(blockId.toString(), type, skillKey, level, null);
        sendLockResult(source, result, blockId.toString() + " (" + blockType + ")", skillKey, level);
        reloadAndSync(source);
        return 1;
    }

    private static int executeLockBlockIdCommand(CommandSourceStack source, Identifier blockId, String blockType, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        if (!BuiltInRegistries.BLOCK.containsKey(blockId)) {
            source.sendFailure(Component.translatable("commands.level.lock.notBlock", blockId));
            return 0;
        }
        String type = blockType.equals("mine") ? "mine" : "block";
        LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(blockId.toString(), type, skillKey, level, null);
        sendLockResult(source, result, blockId.toString() + " (" + blockType + ")", skillKey, level);
        reloadAndSync(source);
        return 1;
    }

    private static int executeLockEntityCommand(CommandSourceStack source, Entity entity, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        if (entity instanceof Player) {
            source.sendFailure(Component.translatable("commands.level.lock.playerEntity"));
            return 0;
        }
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(entityId.toString(), "entity", skillKey, level, null);
        sendLockResult(source, result, entityId.toString() + " (entity)", skillKey, level);
        reloadAndSync(source);
        return 1;
    }

    private static int executeLockEntityIdCommand(CommandSourceStack source, Identifier entityId, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
            source.sendFailure(Component.translatable("commands.level.lock.notEntity", entityId));
            return 0;
        }
        if (entityId.equals(BuiltInRegistries.ENTITY_TYPE.getKey(EntityType.PLAYER))) {
            source.sendFailure(Component.translatable("commands.level.lock.playerEntity"));
            return 0;
        }
        LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(entityId.toString(), "entity", skillKey, level, null);
        sendLockResult(source, result, entityId.toString() + " (entity)", skillKey, level);
        reloadAndSync(source);
        return 1;
    }

    private static boolean validateLockArgs(CommandSourceStack source, String skillKey, int level) {
        if (ConfigInit.CONFIG.dataMode != LevelZRefabricatedConfig.DataMode.CUSTOM) {
            source.sendFailure(Component.translatable("commands.level.lock.customOnly"));
            return false;
        }
        if (level < 0) {
            source.sendFailure(Component.translatable("commands.level.lock.invalidLevel", level));
            return false;
        }
        if (!skillKey.equals("level") && findSkill(skillKey) == null) {
            source.sendFailure(Component.translatable("commands.level.lock.invalidSkill", skillKey));
            return false;
        }
        return true;
    }

    private static ServerPlayer getLookPlayer(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.translatable("commands.level.lock.playerOnly"));
            return null;
        }
        return player;
    }

    private static BlockHitResult playerLookAt(ServerPlayer player) {
        Vec3 from = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 to = from.add(look.scale(6.0D));
        ClipContext context = new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player);
        return player.level().clip(context);
    }

    private static int executeLockCommand(CommandSourceStack source, String target, String type, String skillKey, int level) {
        if (!validateLockArgs(source, skillKey, level)) {
            return 0;
        }
        String display;
        if (type.equals("enchant")) {
            Map<String, Integer> enchantLevels = getBookEnchantments(source);
            if (enchantLevels == null) {
                return 0;
            }
            LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock("", "enchant", skillKey, level, enchantLevels);
            display = String.join(", ", enchantLevels.keySet()) + " (enchant)";
            sendLockResult(source, result, display, skillKey, level);
            reloadAndSync(source);
            return 1;
        }
        Identifier itemId = resolveTargetIdentifier(source, target, type);
        if (itemId == null) {
            return 0;
        }
        LockedRestrictionStore.LockResult result = LockedRestrictionStore.lock(itemId.toString(), type, skillKey, level, null);
        display = itemId.toString() + " (" + type + ")";
        sendLockResult(source, result, display, skillKey, level);
        reloadAndSync(source);
        return 1;
    }

    private static void sendLockResult(CommandSourceStack source, LockedRestrictionStore.LockResult result, String display, String skillKey, int level) {
        switch (result) {
            case ADDED -> source.sendSuccess(() -> Component.translatable("commands.level.lock.added", display, skillKey, level), true);
            case UPDATED -> source.sendSuccess(() -> Component.translatable("commands.level.lock.updated", display, skillKey, level), true);
            case GROUPED -> source.sendSuccess(() -> Component.translatable("commands.level.lock.grouped", display, skillKey, level), true);
            case EXISTING -> source.sendSuccess(() -> Component.translatable("commands.level.lock.existing", display, skillKey, level), false);
        }
    }

    private static Map<String, Integer> getBookEnchantments(CommandSourceStack source) {
        ServerPlayer player;
        try {
            player = source.getPlayerOrException();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            source.sendFailure(Component.translatable("commands.level.lock.playerOnly"));
            return null;
        }
        ItemStack stack = player.getMainHandItem();
        if (!stack.is(Items.ENCHANTED_BOOK)) {
            source.sendFailure(Component.translatable("commands.level.lock.enchantHand"));
            return null;
        }
        Map<String, Integer> enchantments = new LinkedHashMap<>();
        stack.getEnchantments().entrySet().forEach(entry -> enchantments.put(entry.getKey().getRegisteredName(), entry.getIntValue()));
        if (enchantments.isEmpty()) {
            source.sendFailure(Component.translatable("commands.level.lock.enchantHand"));
            return null;
        }
        return enchantments;
    }

    private static int executeUnlockCommand(CommandSourceStack source, String target, String type) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        if (type.equals("enchant")) {
            Map<String, Integer> enchantLevels = getBookEnchantments(source);
            if (enchantLevels == null) {
                return 0;
            }
            boolean any = false;
            for (Map.Entry<String, Integer> entry : enchantLevels.entrySet()) {
                if (LockedRestrictionStore.unlock(entry.getKey(), "enchant", entry.getValue())) {
                    any = true;
                }
            }
            if (!any) {
                source.sendFailure(Component.translatable("commands.level.unlock.notFound", String.join(", ", enchantLevels.keySet())));
                return 0;
            }
            reloadAndSync(source);
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", String.join(", ", enchantLevels.keySet())), true);
            return 1;
        }
        Identifier itemId = resolveTargetIdentifier(source, target, type);
        if (itemId == null) {
            return 0;
        }
        String display = itemId.toString() + " (" + type + ")";
        if (LockedRestrictionStore.unlock(itemId.toString(), type, 0)) {
            reloadAndSync(source);
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", display), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.level.unlock.notFound", display));
        return 0;
    }

    private static boolean validateUnlockArgs(CommandSourceStack source) {
        if (ConfigInit.CONFIG.dataMode != LevelZRefabricatedConfig.DataMode.CUSTOM) {
            source.sendFailure(Component.translatable("commands.level.unlock.customOnly"));
            return false;
        }
        return true;
    }

    private static int executeUnlockVaultCommand(CommandSourceStack source) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        ServerPlayer player = getLookPlayer(source);
        if (player == null) {
            return 0;
        }
        BlockHitResult hit = playerLookAt(player);
        if (hit == null) {
            source.sendFailure(Component.translatable("commands.level.unlock.noLookBlock"));
            return 0;
        }
        BlockEntity blockEntity = player.level().getBlockEntity(hit.getBlockPos());
        if (!(blockEntity instanceof Container container)) {
            source.sendFailure(Component.translatable("commands.level.unlock.notVault"));
            return 0;
        }
        Set<String> itemIds = new LinkedHashSet<>();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!stack.isEmpty()) {
                itemIds.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
            }
        }
        if (itemIds.isEmpty()) {
            source.sendFailure(Component.translatable("commands.level.unlock.emptyVault"));
            return 0;
        }
        int unlocked = 0;
        for (String itemId : itemIds) {
            if (LockedRestrictionStore.unlock(itemId, "use", 0)) {
                unlocked++;
            }
        }
        if (unlocked == 0) {
            source.sendFailure(Component.translatable("commands.level.unlock.notFound", String.join(", ", itemIds)));
            return 0;
        }
        reloadAndSync(source);
        final int finalUnlocked = unlocked;
        final int finalTotal = itemIds.size();
        source.sendSuccess(() -> Component.translatable("commands.level.unlock.vaultUnlocked", finalUnlocked, finalTotal), true);
        return 1;
    }

    private static int executeUnlockBlockCommand(CommandSourceStack source, String blockType) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        ServerPlayer player = getLookPlayer(source);
        if (player == null) {
            return 0;
        }
        BlockHitResult hit = playerLookAt(player);
        if (hit == null) {
            source.sendFailure(Component.translatable("commands.level.unlock.noLookBlock"));
            return 0;
        }
        Block block = player.level().getBlockState(hit.getBlockPos()).getBlock();
        Identifier blockId = LevelManager.resolveRestrictionBlockId(block);
        String type = blockType.equals("mine") ? "mine" : "block";
        String display = blockId.toString() + " (" + blockType + ")";
        if (LockedRestrictionStore.unlock(blockId.toString(), type, 0)) {
            reloadAndSync(source);
            final String finalDisplay = display;
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", finalDisplay), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.level.unlock.notFound", display));
        return 0;
    }

    private static int executeUnlockBlockIdCommand(CommandSourceStack source, Identifier blockId, String blockType) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        if (!BuiltInRegistries.BLOCK.containsKey(blockId)) {
            source.sendFailure(Component.translatable("commands.level.lock.notBlock", blockId));
            return 0;
        }
        String type = blockType.equals("mine") ? "mine" : "block";
        String display = blockId.toString() + " (" + blockType + ")";
        if (LockedRestrictionStore.unlock(blockId.toString(), type, 0)) {
            reloadAndSync(source);
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", display), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.level.unlock.notFound", display));
        return 0;
    }

    private static int executeUnlockEntityCommand(CommandSourceStack source, Entity entity) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        Identifier entityId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String display = entityId.toString() + " (entity)";
        if (LockedRestrictionStore.unlock(entityId.toString(), "entity", 0)) {
            reloadAndSync(source);
            final String finalDisplay = display;
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", finalDisplay), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.level.unlock.notFound", display));
        return 0;
    }

    private static int executeUnlockEntityIdCommand(CommandSourceStack source, Identifier entityId) {
        if (!validateUnlockArgs(source)) {
            return 0;
        }
        if (!BuiltInRegistries.ENTITY_TYPE.containsKey(entityId)) {
            source.sendFailure(Component.translatable("commands.level.lock.notEntity", entityId));
            return 0;
        }
        String display = entityId.toString() + " (entity)";
        if (LockedRestrictionStore.unlock(entityId.toString(), "entity", 0)) {
            reloadAndSync(source);
            source.sendSuccess(() -> Component.translatable("commands.level.unlock.success", display), true);
            return 1;
        }
        source.sendFailure(Component.translatable("commands.level.unlock.notFound", display));
        return 0;
    }

    private static void reloadAndSync(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        reloadData(server);
        for (ServerPlayer serverPlayer : server.getPlayerList().getPlayers()) {
            PacketHelper.updateRestrictions(serverPlayer);
        }
    }

    private static void reloadData(MinecraftServer server) {
        LevelDataLoader.reloadNow(server);
    }

    private static Skill findSkill(String skillKey) {
        for (Skill skill : LevelManager.SKILLS.values()) {
            if (skill.getKey().equals(skillKey)) {
                return skill;
            }
        }
        return null;
    }

    private static Identifier resolveTargetIdentifier(CommandSourceStack source, String target, String type) {
        Identifier id;
        if (target.equals("hand") || target.equals("minecraft:hand")) {
            ServerPlayer player;
            try {
                player = source.getPlayerOrException();
            } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
                source.sendFailure(Component.translatable("commands.level.unlock.playerOnly"));
                return null;
            }
            ItemStack stack = player.getMainHandItem();
            if (stack.isEmpty()) {
                source.sendFailure(Component.translatable("commands.level.unlock.emptyHand"));
                return null;
            }
            id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        } else {
            try {
                id = Identifier.parse(target);
                if (!BuiltInRegistries.ITEM.containsKey(id)) {
                    source.sendFailure(Component.translatable("commands.level.unlock.invalidItem", target));
                    return null;
                }
            } catch (Exception e) {
                source.sendFailure(Component.translatable("commands.level.unlock.invalidItem", target));
                return null;
            }
        }
        String category = LockedRestrictionStore.categoryFor(type);
        if (category.equals("blocks") || category.equals("mining")) {
            if (!BuiltInRegistries.BLOCK.containsKey(id)) {
                source.sendFailure(Component.translatable("commands.level.lock.notBlock", id));
                return null;
            }
        }
        return id;
    }

}
