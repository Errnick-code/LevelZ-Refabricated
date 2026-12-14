package dev.errnicraft.levelz_refabricated.network.packet;

import dev.errnicraft.levelz_refabricated.LevelZRefabricated;
import dev.errnicraft.levelz_refabricated.level.SkillAttribute;
import dev.errnicraft.levelz_refabricated.level.SkillBonus;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

public record SkillSyncPacket(List<Integer> skillIds, List<String> skillKeys, List<Integer> skillMaxLevels, List<SkillAttributesRecord> skillAttributes,
                              SkillBonusesRecord skillBonuses) implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<SkillSyncPacket> PACKET_ID = new CustomPacketPayload.Type<>(LevelZRefabricated.identifierOf("skill_sync_packet"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SkillSyncPacket> PACKET_CODEC = StreamCodec.ofMember((value, buf) -> {
        buf.writeCollection(value.skillIds, FriendlyByteBuf::writeInt);
        buf.writeCollection(value.skillKeys, FriendlyByteBuf::writeUtf);
        buf.writeCollection(value.skillMaxLevels, FriendlyByteBuf::writeInt);
        buf.writeCollection(value.skillAttributes, (bufx, list) -> new SkillAttributesRecord(list.skillAttributes()).write(bufx));
        value.skillBonuses.write(buf);
    }, buf -> new SkillSyncPacket(buf.readList(FriendlyByteBuf::readInt), buf.readList(FriendlyByteBuf::readUtf), buf.readList(FriendlyByteBuf::readInt), buf.readList(SkillAttributesRecord::read), SkillBonusesRecord.read(buf)));

    public record SkillAttributesRecord(List<SkillAttribute> skillAttributes) {

        public void write(FriendlyByteBuf buf) {
            buf.writeInt(skillAttributes().size());
            for (int i = 0; i < skillAttributes().size(); i++) {
                SkillAttribute skillAttribute = skillAttributes().get(i);
                buf.writeInt(skillAttribute.getId());
                buf.writeUtf(skillAttribute.getAttibute().getRegisteredName());
                buf.writeFloat(skillAttribute.getBaseValue());
                buf.writeFloat(skillAttribute.getLevelValue());
                buf.writeUtf(skillAttribute.getOperation().getSerializedName());

            }
        }

        public static SkillAttributesRecord read(FriendlyByteBuf buf) {
            List<SkillAttribute> skillAttributes = new ArrayList<>();
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                int id = buf.readInt();
                Holder<Attribute> attibute = BuiltInRegistries.ATTRIBUTE.get(Identifier.parse(buf.readUtf())).get();
                float baseValue = buf.readFloat();
                float levelValue = buf.readFloat();
                AttributeModifier.Operation operation = AttributeModifier.Operation.valueOf(buf.readUtf().toUpperCase());
                skillAttributes.add(new SkillAttribute(id, attibute, baseValue, levelValue, operation));
            }
            return new SkillAttributesRecord(skillAttributes);
        }

    }

    public record SkillBonusesRecord(List<SkillBonus> skillBonuses) {

        public void write(FriendlyByteBuf buf) {
            buf.writeInt(skillBonuses().size());
            for (int i = 0; i < skillBonuses().size(); i++) {
                SkillBonus skillBonus = skillBonuses().get(i);
                buf.writeUtf(skillBonus.getKey());
                buf.writeInt(skillBonus.getId());
                buf.writeInt(skillBonus.getLevel());
            }
        }

        public static SkillBonusesRecord read(FriendlyByteBuf buf) {
            List<SkillBonus> skillBonuses = new ArrayList<>();
            int size = buf.readInt();
            for (int i = 0; i < size; i++) {
                String key = buf.readUtf();
                int id = buf.readInt();
                int level = buf.readInt();
                skillBonuses.add(new SkillBonus(key, id, level));
            }
            return new SkillBonusesRecord(skillBonuses);
        }

    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return PACKET_ID;
    }

}
