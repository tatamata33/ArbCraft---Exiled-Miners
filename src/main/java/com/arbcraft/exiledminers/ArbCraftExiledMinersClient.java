package com.arbcraft.exiledminers;

import com.arbcraft.exiledminers.client.TalentScreen;
import com.arbcraft.exiledminers.client.PyramidGuardianRenderer;
import com.arbcraft.exiledminers.client.UpgradeBenchScreen;
import com.arbcraft.exiledminers.data.FoodCapacity;
import com.arbcraft.exiledminers.data.LevelData;
import com.arbcraft.exiledminers.data.LevelProgress;
import com.arbcraft.exiledminers.data.Skill;
import com.arbcraft.exiledminers.pyramid.PyramidContent;
import com.arbcraft.exiledminers.workshop.BenchUpgrade;
import com.arbcraft.exiledminers.workshop.WorkshopContent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodConstants;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import org.lwjgl.glfw.GLFW;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = ArbCraftExiledMiners.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = ArbCraftExiledMiners.MODID, value = Dist.CLIENT)
public class ArbCraftExiledMinersClient {
    private static final Skill[] HUD_SKILLS = Skill.values();
    private static final KeyMapping OPEN_TALENTS = new KeyMapping("key.arbcraftexiledminers.talents",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, "key.categories.arbcraftexiledminers");
    private static final ModConfigSpec.Builder CLIENT_CONFIG = new ModConfigSpec.Builder();
    private static final ModConfigSpec.BooleanValue SHOW_SKILLS_HUD = CLIENT_CONFIG
            .comment("Show profession levels and XP progress on the HUD.")
            .define("showMiningHud", true);
    private static final ModConfigSpec CLIENT_SPEC = CLIENT_CONFIG.build();

    public ArbCraftExiledMinersClient(ModContainer container) {
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        ArbCraftExiledMiners.LOGGER.info("HELLO FROM CLIENT SETUP");
        ArbCraftExiledMiners.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }

    @SubscribeEvent
    static void registerHud(RegisterGuiLayersEvent event) {
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath(ArbCraftExiledMiners.MODID, "skill_levels"),
                (graphics, deltaTracker) -> renderSkillsHud(graphics));
    }

    @SubscribeEvent
    static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(OPEN_TALENTS);
    }

    @SubscribeEvent
    static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(WorkshopContent.MENU.get(), UpgradeBenchScreen::new);
    }

    @SubscribeEvent
    static void registerEntityRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(PyramidContent.GUARDIAN.get(), PyramidGuardianRenderer::new);
    }

    @SubscribeEvent
    static void registerEntityLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(PyramidGuardianRenderer.HEADDRESS, PyramidGuardianRenderer::headdressLayerDefinition);
    }

    @SubscribeEvent
    static void showUpgrades(ItemTooltipEvent event) {
        BenchUpgrade.appendTooltip(event.getItemStack(), event.getToolTip());
    }

    @SubscribeEvent
    static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            LevelProgress.View adventuring = minecraft.player.getExistingDataOrNull(LevelProgress.attachment(Skill.ADVENTURING));
            int capacity = adventuring == null ? FoodConstants.MAX_FOOD : FoodCapacity.fromAdventuring(adventuring.progress());
            ((FoodCapacity) minecraft.player.getFoodData()).arbcraft$setFoodCapacity(capacity);
        }
        while (OPEN_TALENTS.consumeClick()) {
            if (minecraft.player != null && minecraft.screen == null) {
                minecraft.setScreen(new TalentScreen());
            }
        }
    }

    private static void renderSkillsHud(GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null || minecraft.options.hideGui
                || minecraft.getDebugOverlay().showDebugScreen() || !SHOW_SKILLS_HUD.getAsBoolean()) {
            return;
        }

        int y = 8;
        for (Skill skill : HUD_SKILLS) {
            LevelProgress.View view = minecraft.player.getExistingDataOrNull(LevelProgress.attachment(skill));
            if (view != null) {
                renderSkill(graphics, minecraft, skill, view.progress(), y);
                y += 27;
                if (skill == Skill.ADVENTURING) {
                    renderFoodCapacity(graphics, minecraft, view.progress());
                }
            }
        }
    }

    private static void renderFoodCapacity(GuiGraphics graphics, Minecraft minecraft, LevelData.Entry adventuring) {
        int capacity = FoodCapacity.fromAdventuring(adventuring);
        if (capacity > FoodConstants.MAX_FOOD && minecraft.gameMode != null && minecraft.gameMode.canHurtPlayer()
                && minecraft.getCameraEntity() == minecraft.player) {
            Component food = Component.translatable("arbcraftexiledminers.talent.hearty_appetite.hud",
                    minecraft.player.getFoodData().getFoodLevel(), capacity);
            int right = graphics.guiWidth() / 2 + 91;
            graphics.drawString(minecraft.font, food, right - minecraft.font.width(food),
                    graphics.guiHeight() - 59, 0xFFFFD780);
        }
    }

    private static void renderSkill(GuiGraphics graphics, Minecraft minecraft, Skill skill, LevelData.Entry progress, int y) {
        int target = LevelData.xpForNext(progress.level());
        Component title = Component.translatable("arbcraftexiledminers.level.title", skill.displayName(), progress.level());
        Component xpText = Component.translatable("arbcraftexiledminers.level.xp", progress.xp(), target);
        int x = 8;
        int width = Math.max(106, Math.max(minecraft.font.width(title), minecraft.font.width(xpText)));
        int filled = (int) ((long) width * progress.xp() / target);

        graphics.fill(x, y, x + width + 10, y + 25, 0xD91A2026);
        graphics.drawString(minecraft.font, title, x + 5, y + 2, 0xFFFFD780);
        graphics.drawString(minecraft.font, xpText, x + 5, y + 12, 0xFFF2F2F2);
        graphics.fill(x + 5, y + 21, x + 5 + width, y + 23, 0xFF414D55);
        graphics.fill(x + 5, y + 21, x + 5 + filled, y + 23, 0xFFFFC45B);
    }
}
