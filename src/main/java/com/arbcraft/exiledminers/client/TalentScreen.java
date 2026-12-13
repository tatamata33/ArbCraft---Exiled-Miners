package com.arbcraft.exiledminers.client;

import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.arbcraft.exiledminers.data.TalentConfig;
import com.arbcraft.exiledminers.events.WorldBorderProgression;
import com.arbcraft.exiledminers.network.UnlockTalentPayload;
import com.arbcraft.exiledminers.network.UpgradeProgressionPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.border.WorldBorder;
import net.neoforged.neoforge.network.PacketDistributor;

public final class TalentScreen extends Screen {
    private static final String TEXT = "arbcraftexiledminers.talent.";
    private static final String ATTRIBUTE = "arbcraftexiledminers.attribute.";
    private static final String BORDER = "arbcraftexiledminers.border.";
    private static final int PANEL_HEIGHT = 228;
    private static final int GOLD = 0xFFFFCF78;
    private static final int TEXT_COLOR = 0xFFF1F2F4;
    private static final int MUTED = 0xFFB4BDC8;
    private static final Skill[] SKILLS = Skill.values();
    private static final String[] ROMAN_TIERS = {"I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X"};

    private Skill selected = Skill.MINING;
    private boolean heartyAppetite;
    private Button wellFedTab;
    private Button heartyAppetiteTab;
    private Button unlockButton;
    private Button upgradeAttributeButton;
    private Button borderTab;
    private Button expandBorderButton;
    private final Button[] tabs = new Button[SKILLS.length];
    private int left;
    private int top;
    private int panelWidth;

    public TalentScreen() {
        super(Component.translatable(TEXT + "title"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(390, width - 16);
        left = (width - panelWidth) / 2;
        top = (height - PANEL_HEIGHT) / 2;
        Component borderLabel = Component.translatable(BORDER + "tab");
        int borderTabWidth = font.width(borderLabel) + 10;
        int skillLabelsWidth = 0;
        for (Skill skill : SKILLS) {
            skillLabelsWidth += font.width(skill.displayName());
        }
        int padding = Math.max(0, (panelWidth - 36 - borderTabWidth - skillLabelsWidth) / SKILLS.length);
        int tabLeft = left + 10;
        for (int i = 0; i < SKILLS.length; i++) {
            Skill skill = SKILLS[i];
            Component label = skill.displayName();
            int tabWidth = font.width(label) + padding;
            tabs[i] = addRenderableWidget(Button.builder(label, button -> select(skill))
                    .bounds(tabLeft, top + 32, tabWidth, 20).build());
            tabLeft += tabWidth + 4;
        }
        borderTab = addRenderableWidget(Button.builder(borderLabel, button -> select(null))
                .bounds(left + panelWidth - 10 - borderTabWidth, top + 32, borderTabWidth, 20).build());
        addRenderableWidget(Button.builder(Component.literal("×"), button -> onClose())
                .bounds(left + panelWidth - 26, top + 8, 16, 16).build());
        int talentTabWidth = (panelWidth - 24) / 2;
        wellFedTab = addRenderableWidget(Button.builder(Component.translatable(TEXT + "adventuring.name"),
                        button -> selectAdventuringTalent(false))
                .bounds(left + 10, top + 83, talentTabWidth, 20).build());
        heartyAppetiteTab = addRenderableWidget(Button.builder(Component.translatable(TEXT + "hearty_appetite.name"),
                        button -> selectAdventuringTalent(true))
                .bounds(left + 14 + talentTabWidth, top + 83, talentTabWidth, 20).build());
        unlockButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
                    LevelProgress.View view = currentView();
                    if (view != null) {
                        boolean spendPoint = view.progress().level() < requiredLevel(view);
                        PacketDistributor.sendToServer(new UnlockTalentPayload(selected.ordinal(), heartyAppetite, spendPoint));
                    }
                })
                .bounds(width / 2 - 76, top + 168, 152, 20).build());
        upgradeAttributeButton = addRenderableWidget(Button.builder(Component.literal("+"), button -> {
                    LevelProgress.View view = currentView();
                    if (view != null) {
                        PacketDistributor.sendToServer(UpgradeProgressionPayload.attribute(selected, view.progress().attributeTier()));
                    }
                }).tooltip(Tooltip.create(Component.translatable(ATTRIBUTE + "cost")))
                .bounds(left + panelWidth - 32, top + 197, 20, 20).build());
        expandBorderButton = addRenderableWidget(Button.builder(Component.empty(), button -> {
                    int expansions = borderExpansions();
                    if (expansions >= 0) {
                        PacketDistributor.sendToServer(UpgradeProgressionPayload.border(expansions));
                    }
                })
                .bounds(width / 2 - 110, top + 168, 220, 20).build());
        select(selected);
    }

    private void select(Skill skill) {
        selected = skill;
        for (int i = 0; i < SKILLS.length; i++) {
            tabs[i].active = SKILLS[i] != selected;
        }
        borderTab.active = selected != null;
        unlockButton.visible = selected != null;
        upgradeAttributeButton.visible = selected != null;
        expandBorderButton.visible = selected == null;
        wellFedTab.visible = selected == Skill.ADVENTURING;
        heartyAppetiteTab.visible = wellFedTab.visible;
        selectAdventuringTalent(wellFedTab.visible && heartyAppetite);
    }

    private void selectAdventuringTalent(boolean selectHeartyAppetite) {
        heartyAppetite = selectHeartyAppetite;
        wellFedTab.active = heartyAppetite;
        heartyAppetiteTab.active = !heartyAppetite;
        refreshButton();
    }

    @Override
    public void tick() {
        refreshButton();
    }

    private void refreshButton() {
        if (selected == null) {
            refreshBorderButton();
            return;
        }
        LevelProgress.View view = currentView();
        upgradeAttributeButton.active = view != null && view.skillPoints() > 0
                && view.progress().attributeTier() < Skill.MAX_ATTRIBUTE_TIER;
        unlockButton.active = view != null && !unlocked(view.progress())
                && (view.progress().level() >= requiredLevel(view) || view.skillPoints() > 0);
        if (view == null) {
            unlockButton.setMessage(Component.translatable(TEXT + "loading"));
        } else if (unlocked(view.progress())) {
            unlockButton.setMessage(Component.translatable(TEXT + "unlocked"));
        } else if (view.progress().level() >= requiredLevel(view)) {
            unlockButton.setMessage(Component.translatable(TEXT + "unlock"));
        } else if (view.skillPoints() > 0) {
            unlockButton.setMessage(Component.translatable(TEXT + "spend_point"));
        } else {
            unlockButton.setMessage(Component.translatable(TEXT + "requires", requiredLevel(view)));
        }
    }

    private void refreshBorderButton() {
        int expansions = borderExpansions();
        if (expansions < 0 || minecraft.level == null) {
            expandBorderButton.active = false;
            expandBorderButton.setMessage(Component.translatable(TEXT + "loading"));
            return;
        }
        int cost = WorldBorderProgression.nextCost(expansions);
        boolean atLimit = minecraft.level.getWorldBorder().getLerpTarget() >= WorldBorder.MAX_SIZE;
        expandBorderButton.active = !atLimit && minecraft.player.experienceLevel >= cost;
        expandBorderButton.setMessage(atLimit ? Component.translatable(BORDER + "max")
                : Component.translatable(BORDER + "expand", cost));
    }

    private int borderExpansions() {
        if (minecraft.player == null) {
            return -1;
        }
        Integer expansions = minecraft.player.getExistingDataOrNull(LevelProgress.BORDER_EXPANSIONS.get());
        return expansions == null ? -1 : expansions;
    }

    private boolean unlocked(LevelData.Entry progress) {
        return heartyAppetite ? progress.heartyAppetiteUnlocked() : progress.talentUnlocked();
    }

    private int requiredLevel(LevelProgress.View view) {
        return heartyAppetite ? view.heartyAppetiteRequiredLevel() : view.requiredLevel();
    }

    private LevelProgress.View currentView() {
        return minecraft.player == null || selected == null ? null
                : minecraft.player.getExistingDataOrNull(LevelProgress.attachment(selected));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(left, top, left + panelWidth, top + PANEL_HEIGHT, 0xFF161C24);
        graphics.renderOutline(left, top, panelWidth, PANEL_HEIGHT, 0xFF465261);
        graphics.fill(left + 10, top + 26, left + panelWidth - 10, top + 27, 0xFF465261);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawString(font, title, left + 10, top + 12, GOLD);

        if (selected == null) {
            renderBorder(graphics);
            return;
        }
        LevelProgress.View view = currentView();
        if (view == null) {
            return;
        }
        graphics.drawString(font, Component.translatable(TEXT + "points", view.skillPoints()),
                left + panelWidth / 2, top + 12, MUTED);

        LevelData.Entry progress = view.progress();
        int xpTarget = LevelData.xpForNext(progress.level());
        Component status = Component.translatable("arbcraftexiledminers.level.status",
                selected.displayName(), progress.level(), progress.xp(), xpTarget);
        graphics.drawCenteredString(font, status, width / 2, top + 59, MUTED);

        int barWidth = panelWidth - 44;
        int barLeft = left + 22;
        int filled = (int) ((long) barWidth * progress.xp() / xpTarget);
        graphics.fill(barLeft, top + 73, barLeft + barWidth, top + 76, 0xFF3A4655);
        if (filled > 0) {
            graphics.fill(barLeft, top + 73, barLeft + filled, top + 76, GOLD);
        }
        int nodeLeft = left + 10;
        int nodeTop = top + 109;
        if (selected != Skill.ADVENTURING) {
            graphics.fill(width / 2, top + 76, width / 2 + 1, nodeTop, 0xFF69798B);
        }
        graphics.fill(nodeLeft, nodeTop, left + panelWidth - 10, nodeTop + 51, 0xFF222C37);
        graphics.renderOutline(nodeLeft, nodeTop, panelWidth - 20, 51,
                unlocked(progress) ? GOLD : 0xFF465261);
        graphics.renderItem(heartyAppetite ? Items.COOKED_BEEF.getDefaultInstance() : icon(selected),
                nodeLeft + 10, nodeTop + 17);
        String talentKey = TEXT + (heartyAppetite ? "hearty_appetite" : selected.id());
        graphics.drawString(font, Component.translatable(talentKey + ".name"),
                nodeLeft + 36, nodeTop + 8, GOLD);
        Component description = Component.translatable(talentKey + ".description",
                view.bonus(), TalentConfig.FOOD_LEVEL_THRESHOLD);
        graphics.drawWordWrap(font, description, nodeLeft + 36, nodeTop + 22, panelWidth - 66, TEXT_COLOR);

        int tier = progress.attributeTier();
        Component attribute = tier == 0 ? Component.translatable(ATTRIBUTE + "untrained", selected.attributeName())
                : Component.translatable(ATTRIBUTE + "tier", selected.attributeName(), ROMAN_TIERS[tier - 1]);
        graphics.drawString(font, attribute, left + 10, top + 194, GOLD);
        graphics.drawString(font, Component.translatable(ATTRIBUTE + "effect",
                selected.attributeBonus(tier), selected.attributeBonus(1)), left + 10, top + 207, MUTED);
    }

    private void renderBorder(GuiGraphics graphics) {
        if (borderExpansions() < 0 || minecraft.level == null) {
            return;
        }
        WorldBorder border = minecraft.level.getWorldBorder();
        long size = Math.round(border.getSize());
        long next = Math.round(WorldBorderProgression.nextSize(border.getLerpTarget()));
        graphics.drawCenteredString(font, Component.translatable(BORDER + "size", size, size),
                width / 2, top + 80, GOLD);
        graphics.drawCenteredString(font, Component.translatable(BORDER + "next_size", next, next),
                width / 2, top + 103, MUTED);
        graphics.drawCenteredString(font, Component.translatable(BORDER + "xp", minecraft.player.experienceLevel),
                width / 2, top + 130, TEXT_COLOR);
    }

    private static ItemStack icon(Skill skill) {
        return switch (skill) {
            case MINING -> Items.IRON_PICKAXE.getDefaultInstance();
            case FIGHTING -> Items.IRON_SWORD.getDefaultInstance();
            case ADVENTURING -> Items.COMPASS.getDefaultInstance();
            case ARCHERY -> Items.BOW.getDefaultInstance();
        };
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
