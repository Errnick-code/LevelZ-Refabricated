package dev.errnicraft.levelz_refabricated.screen;

import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import dev.errnicraft.levelz_refabricated.LevelZRefabricated;
import dev.errnicraft.levelz_refabricated.init.KeyInit;
import dev.errnicraft.levelz_refabricated.level.LevelManager;
import dev.errnicraft.levelz_refabricated.level.Skill;
import dev.errnicraft.levelz_refabricated.level.SkillBonus;
import dev.errnicraft.levelz_refabricated.level.restriction.PlayerRestriction;
import dev.errnicraft.levelz_refabricated.screen.widget.LineWidget;
import net.libz.api.Tab;
import net.libz.util.DrawTabHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Environment(EnvType.CLIENT)
public class SkillInfoScreen extends Screen implements Tab {

    private static final Logger LOGGER = LogManager.getLogger("LevelZ");

    public static final Identifier BACKGROUND_TEXTURE = LevelZRefabricated.identifierOf("textures/gui/skill_info_background.png");

    private final int backgroundWidth = 200;
    private final int backgroundHeight = 215;
    private int x;
    private int y;

    private final List<LineWidget> lines = new ArrayList<>();

    private final Skill skill;
    private final LevelManager levelManager;

    private int lineIndex = 0;

    private boolean draggingScrollbar = false;

    public SkillInfoScreen(LevelManager levelManager, int skillId) {
        super(LevelManager.SKILLS.get(skillId).getText());
        this.skill = LevelManager.SKILLS.get(skillId);
        this.levelManager = levelManager;
    }

    @Override
    protected void init() {
        super.init();

        this.x = (this.width - this.backgroundWidth) / 2;
        this.y = (this.height - this.backgroundHeight) / 2;

        for (int i = 0; i < 50; i++) {
            String skillExtra = "skill.levelz." + this.skill.getKey() + "." + i;
            Component skillExtraText = Component.translatable(skillExtra);

            if (skillExtraText.getString().equals(skillExtra)) {
                break;
            }
            this.lines.add(new LineWidget(this.minecraft, skillExtraText, null, 0));
        }
        if (!this.lines.isEmpty()) {
            this.lines.addFirst(new LineWidget(this.minecraft, Component.translatable("skill.levelz.info"), null, 0));
        }
        int skillInfoLines = this.lines.size();
        for (String bonusKey : SkillBonus.BONUS_KEYS) {
            if (LevelManager.BONUSES.containsKey(bonusKey)) {
                SkillBonus bonus = LevelManager.BONUSES.get(bonusKey);
                if (bonus.getId() == this.skill.getId()) {
                    for (int i = 0; i < 50; i++) {
                        String bonusInfo = "bonus.levelz." + bonus.getKey() + "." + i;
                        Component bonusInfoText = Component.translatable(bonusInfo, Component.translatable("text.levelz.gui.short_lower_level", bonus.getLevel()));

                        if (bonusInfoText.getString().equals(bonusInfo)) {
                            break;
                        }
                        if (bonusInfoText.getString().startsWith("---")) {
                            break;
                        }
                        this.lines.add(new LineWidget(this.minecraft, bonusInfoText, null, 0));
                    }
                }
            }
        }
        if (this.lines.size() > skillInfoLines) {
            this.lines.add(skillInfoLines, new LineWidget(this.minecraft, Component.translatable("bonus.levelz.info"), null, 0));
        }

        addRestrictionLines(LevelManager.ITEM_RESTRICTIONS, Component.translatable("restriction.levelz.item_usage").withStyle(ChatFormatting.BOLD), 0);
        addRestrictionLines(LevelManager.BLOCK_RESTRICTIONS, Component.translatable("restriction.levelz.block_usage").withStyle(ChatFormatting.BOLD), 1);
        addRestrictionLines(LevelManager.ENTITY_RESTRICTIONS, Component.translatable("restriction.levelz.entity_usage").withStyle(ChatFormatting.BOLD), 2);
        addRestrictionLines(LevelManager.ENCHANTMENT_RESTRICTIONS, Component.translatable("restriction.levelz.enchantments").withStyle(ChatFormatting.BOLD), 3);
        addRestrictionLines(LevelManager.POTION_RESTRICTIONS, Component.translatable("restriction.levelz.potions").withStyle(ChatFormatting.BOLD), 4);
    }

    private void addRestrictionLines(Map<Integer, PlayerRestriction> levelRestrictions, Component restrictionText, int code) {

        Map<Integer, Map<Integer, PlayerRestriction>> map = new TreeMap<>();

        for (Map.Entry<Integer, PlayerRestriction> itemRestriction : levelRestrictions.entrySet()) {

            for (Map.Entry<Integer, Integer> specificRestriction : itemRestriction.getValue().getSkillLevelRestrictions().entrySet()) {
                if (specificRestriction.getKey() == this.skill.getId()) {
                    if (map.containsKey(specificRestriction.getValue())) {
                        map.get(specificRestriction.getValue()).put(itemRestriction.getKey(), itemRestriction.getValue());
                    } else {
                        Map<Integer, PlayerRestriction> newMap = new TreeMap<>();
                        newMap.put(itemRestriction.getKey(), itemRestriction.getValue());
                        map.put(specificRestriction.getValue(), newMap);
                    }
                    break;
                }

            }
        }

        if (!map.isEmpty()) {
            this.lines.add(new LineWidget(this.minecraft, restrictionText, null, 0));
        }
        for (Map.Entry<Integer, Map<Integer, PlayerRestriction>> restrictions : map.entrySet()) {
            this.lines.add(new LineWidget(this.minecraft, Component.translatable("text.levelz.gui.short_level", restrictions.getKey()), null, 0));

            if (restrictions.getValue().size() > 9) {
                Map<Integer, PlayerRestriction> newMap = new TreeMap<>();

                int count = 0;
                for (Map.Entry<Integer, PlayerRestriction> specificRestriction : restrictions.getValue().entrySet()) {
                    newMap.put(specificRestriction.getKey(), specificRestriction.getValue());
                    count++;
                    if (count % 9 == 0) {
                        this.lines.add(new LineWidget(this.minecraft, null, new TreeMap<>(newMap), code));
                        newMap.clear();
                    }
                }
                if (!newMap.isEmpty()) {
                    this.lines.add(new LineWidget(this.minecraft, null, newMap, code));
                }
            } else {
                this.lines.add(new LineWidget(this.minecraft, null, restrictions.getValue(), code));
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.extractRenderState(context, mouseX, mouseY, delta);

        context.text(this.font, this.title, this.x + 7, this.y + 7, 0xFF3F3F3F, false);
        context.text(this.font, Component.translatable("text.levelz.gui.short_level", this.levelManager.getSkillLevel(this.skill.getId())), this.x + 11 + this.font.width(this.title), this.y + 7, 0xFF3F3F3F, false);

        for (int i = 0; i < 10; i++) {
            if (this.lines.size() <= i) {
                break;
            }
            int index = this.lineIndex + i;

            this.lines.get(index).render(context, this.x + 12, this.y + 24 + i * 18, mouseX, mouseY);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        extractTransparentBackground(context);
        context.blit(RenderPipelines.GUI_TEXTURED,BACKGROUND_TEXTURE, this.x, this.y, 0, 0, this.backgroundWidth, this.backgroundHeight, 256, 256);

        if (this.lines.size() > 10) {
            int scrollLevels = this.lines.size() - 10;
            int sliderY = this.lineIndex * 156 / scrollLevels;
            context.blit(RenderPipelines.GUI_TEXTURED,BACKGROUND_TEXTURE, this.x + 186, this.y + 20 + sliderY, 200, 0, 6, 31,256,256);
        } else {
            context.blit(RenderPipelines.GUI_TEXTURED,BACKGROUND_TEXTURE, this.x + 186, this.y + 20, 206, 0, 6, 31,256,256);
        }
        DrawTabHelper.drawTab(minecraft, context, this, this.x, this.y, mouseX, mouseY);
    }

    @Override
    public boolean keyPressed(KeyEvent input) {
        if (this.minecraft.options.keyInventory.matches(input)) {
            this.onClose();
            return true;
        }

        if (KeyInit.screenKey.matches(input)) {
            this.minecraft.setScreen(new PlayerLevelSkillsScreen());
            return true;
        }

        return super.keyPressed(input);
    }

    @Override
    public void onClose() {
        this.minecraft.setScreen(new PlayerLevelSkillsScreen());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent click, boolean doubled) {

        double mouseX = click.x();
        double mouseY = click.y();

        if (isPointWithinBounds(this.x, this.y,16,16, mouseX, mouseY)){
            DrawTabHelper.onTabButtonClick(minecraft, this, this.x, this.y, mouseX, mouseY, false);
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }

        if (this.lines.size() > 10 && isPointWithinBounds(this.x + 186, this.y + 20, 6, 187, mouseX, mouseY)) {
            this.draggingScrollbar = true;
            updateScrollFromMouse(mouseY);
            return true;
        }

        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent click, double deltaX, double deltaY) {
        double mouseY = click.y();
        if (this.draggingScrollbar) {
            updateScrollFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(click, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent click) {
        this.draggingScrollbar = false;
        return super.mouseReleased(click);
    }

    private void updateScrollFromMouse(double mouseY) {
        int maxRow = this.lines.size() - 10;
        this.lineIndex = PlayerLevelSkillsScreen.computeRowFromMouse(mouseY, this.y + 20, 187, 31, maxRow);
    }

    public static boolean isPointWithinBounds(int x, int y, int width, int height, double pointX, double pointY) {
        return pointX >= (double) (x - 1) && pointX < (double) (x + width + 1) && pointY >= (double) (y - 1) && pointY < (double) (y + height + 1);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (this.lines.size() > 10 && PlayerLevelSkillsScreen.isPointWithinBounds(this.x + 7, this.y + 19, 186, 189, mouseX, mouseY)) {
            int maxRow = this.lines.size() - 10;
            int newRow = this.lineIndex;
            newRow = newRow - (int) (verticalAmount);
            if (newRow < 0) {
                this.lineIndex = 0;
            } else {
                this.lineIndex = Math.min(newRow, maxRow);
            }
        }

        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

}
