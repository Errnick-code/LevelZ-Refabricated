package dev.errnicraft.levelz_refabricated.network;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.game.ClientboundUpdateAttributesPacket;
import net.minecraft.world.entity.ai.attributes.Attributes;
import dev.errnicraft.levelz_refabricated.access.LevelManagerAccess;
import dev.errnicraft.levelz_refabricated.editor.RestrictionEditor;
import dev.errnicraft.levelz_refabricated.init.ConfigInit;
import dev.errnicraft.levelz_refabricated.init.CriteriaInit;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import dev.errnicraft.levelz_refabricated.level.PlayerSkill;
import dev.errnicraft.levelz_refabricated.level.Skill;
import dev.errnicraft.levelz_refabricated.network.packet.*;
import dev.errnicraft.levelz_refabricated.util.LevelHelper;
import dev.errnicraft.levelz_refabricated.util.PacketHelper;
import java.util.ArrayList;
import java.util.List;

public class LevelServerPacket {

    public static void init() {
        PayloadTypeRegistry.clientboundPlay().register(OrbPacket.TYPE, OrbPacket.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerLevelSyncPacket.PACKET_ID, PlayerLevelSyncPacket.PACKET_CODEC);

        PayloadTypeRegistry.clientboundPlay().register(SkillSyncPacket.PACKET_ID, SkillSyncPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(PlayerSkillSyncPacket.PACKET_ID, PlayerSkillSyncPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(LevelPacket.PACKET_ID, LevelPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RestrictionPacket.PACKET_ID, RestrictionPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EnchantmentZPacket.PACKET_ID, EnchantmentZPacket.PACKET_CODEC);

        PayloadTypeRegistry.clientboundPlay().register(StatPacket.PACKET_ID, StatPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(ConfigSyncPacket.PACKET_ID, ConfigSyncPacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(StatPacket.PACKET_ID, StatPacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(AttributeSyncPacket.PACKET_ID, AttributeSyncPacket.PACKET_CODEC);

        PayloadTypeRegistry.clientboundPlay().register(EditorDataPacket.PACKET_ID, EditorDataPacket.PACKET_CODEC);
        PayloadTypeRegistry.clientboundPlay().register(EditorResultPacket.PACKET_ID, EditorResultPacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EditorRequestPacket.PACKET_ID, EditorRequestPacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EditorSavePacket.PACKET_ID, EditorSavePacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EditorDeletePacket.PACKET_ID, EditorDeletePacket.PACKET_CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EditorExportPacket.PACKET_ID, EditorExportPacket.PACKET_CODEC);

        ServerPlayNetworking.registerGlobalReceiver(StatPacket.PACKET_ID, (payload, context) -> {
            int id = payload.id();
            int level = payload.level();

            context.server().execute(() -> {
                LevelManager levelManager = ((LevelManagerAccess) context.player()).getLevelManager();
                if (levelManager.getSkillPoints() - level >= 0) {

                    Skill skill = LevelManager.SKILLS.get(id);
                    PlayerSkill playerSkill = levelManager.getPlayerSkills().get(id);

                    if (!ConfigInit.CONFIG.allowHigherSkillLevel && playerSkill.getLevel() >= skill.getMaxLevel()) {
                        return;
                    }
                    if (ConfigInit.CONFIG.allowHigherSkillLevel) {
                        if (playerSkill.getLevel() >= skill.getMaxLevel()) {
                            for (Skill skillCheck : LevelManager.SKILLS.values()) {
                                if (skillCheck.getMaxLevel() > levelManager.getSkillLevel(skillCheck.getId())) {
                                    return;
                                }
                            }
                        }
                    }

                    for (int i = 1; i <= level; i++) {
                        CriteriaInit.SKILL_UP.trigger(context.player(), skill.getKey(), playerSkill.getLevel() + level);
                    }

                    levelManager.setSkillLevel(id, playerSkill.getLevel() + level);
                    levelManager.setSkillPoints(levelManager.getSkillPoints() - level);

                    LevelHelper.updateSkill(context.player(), skill);

                    context.player().setHealth(context.player().getHealth());

                    context.player().connection.send(new ClientboundUpdateAttributesPacket(
                            context.player().getId(),
                            new ArrayList<>(context.player().getAttributes().getSyncableAttributes())
                    ));

                    PacketHelper.updateLevels(context.player());

                    ServerPlayNetworking.send(context.player(), new StatPacket(id, levelManager.getSkillLevel(id)));
                }
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(AttributeSyncPacket.PACKET_ID, (payload, context) -> {
            context.server().execute(() -> {
                context.player().connection.send(new ClientboundUpdateAttributesPacket(
                        context.player().getId(),
                        List.of(context.player().getAttribute(Attributes.ATTACK_DAMAGE))
                ));
            });
        });

        ServerPlayNetworking.registerGlobalReceiver(EditorRequestPacket.PACKET_ID, (payload, context) -> {
            context.server().execute(() -> RestrictionEditor.sendEditorData(context.player(), false));
        });

        ServerPlayNetworking.registerGlobalReceiver(EditorSavePacket.PACKET_ID, (payload, context) -> {
            context.server().execute(() -> RestrictionEditor.save(context.player(), payload.key(), payload.json(), payload.baseHash()));
        });

        ServerPlayNetworking.registerGlobalReceiver(EditorDeletePacket.PACKET_ID, (payload, context) -> {
            context.server().execute(() -> RestrictionEditor.delete(context.player(), payload.key(), payload.baseHash()));
        });

        ServerPlayNetworking.registerGlobalReceiver(EditorExportPacket.PACKET_ID, (payload, context) -> {
            context.server().execute(() -> RestrictionEditor.export(context.player()));
        });
    }
}
