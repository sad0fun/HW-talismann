package ru.holyworld.indicator;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.Locale;

public class HwTalismanIndicatorClient implements ClientModInitializer {

    public record Badge(String id, String label, int color) {}

    public static final String MOD_ID = "hw_talisman_indicator";

    private static final double MAX_WORLD_DISTANCE_SQ = 48.0 * 48.0;
    private static final Matrix4f LAST_VIEW_PROJ = new Matrix4f();
    private static Vec3 lastCameraPos = Vec3.ZERO;
    private static boolean hasCameraMatrix = false;

    @Override
    public void onInitializeClient() {
        WorldRenderEvents.END_MAIN.register(context -> {
            Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
            if (camera == null) {
                hasCameraMatrix = false;
                return;
            }
            lastCameraPos = camera.position();
            LAST_VIEW_PROJ.set(context.matrices().last().pose());
            hasCameraMatrix = true;
        });

        HudRenderCallback.EVENT.register((graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.level == null || mc.options.hideGui) {
                return;
            }
            renderSelfHandHud(graphics, mc);
            renderOtherPlayersHandBadges(graphics, mc, deltaTracker.getGameTimeDeltaPartialTick(true));
        });
    }

    public static Identifier modelId(Badge badge) {
        return Identifier.fromNamespaceAndPath(MOD_ID, "talisman_" + badge.id());
    }

    public static void applyVisualModel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return;
        }
        if (!stack.is(Items.TOTEM_OF_UNDYING)) {
            return;
        }
        Badge badge = match(stack);
        if (badge != null) {
            Identifier target = modelId(badge);
            Identifier current = stack.get(DataComponents.ITEM_MODEL);
            if (!target.equals(current)) {
                stack.set(DataComponents.ITEM_MODEL, target);
            }
        }
    }

    private static void renderSelfHandHud(GuiGraphics graphics, Minecraft mc) {
        Font font = mc.font;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();

        ItemStack mainStack = mc.player.getMainHandItem();
        ItemStack offStack = mc.player.getOffhandItem();
        applyVisualModel(mainStack);
        applyVisualModel(offStack);

        Badge main = match(mainStack);
        Badge off = match(offStack);

        if (main != null) {
            drawHandPill(graphics, font, w - 12, h - 54, "R: " + main.label(), main.color(), true);
        }
        if (off != null) {
            drawHandPill(graphics, font, 12, h - 54, "L: " + off.label(), off.color(), false);
        }
    }

    private static void drawHandPill(GuiGraphics graphics, Font font, int anchorX, int y, String text, int color, boolean rightAlign) {
        int tw = font.width(text);
        int pw = tw + 8;
        int ph = 13;
        int x = rightAlign ? anchorX - pw : anchorX;

        graphics.fill(x, y, x + pw, y + ph, 0xAA0B0F17);
        graphics.fill(x, y, x + pw, y + 1, color);
        graphics.fill(x, y + ph - 1, x + pw, y + ph, color);
        graphics.fill(x, y, x + 1, y + ph, color);
        graphics.fill(x + pw - 1, y, x + pw, y + ph, color);
        graphics.drawString(font, text, x + 4, y + 3, color, true);
    }

    private static void renderOtherPlayersHandBadges(GuiGraphics graphics, Minecraft mc, float partialTick) {
        Font font = mc.font;
        int w = graphics.guiWidth();
        int h = graphics.guiHeight();

        for (AbstractClientPlayer other : mc.level.players()) {
            ItemStack mainStack = other.getMainHandItem();
            ItemStack offStack = other.getOffhandItem();
            applyVisualModel(mainStack);
            applyVisualModel(offStack);

            if (!hasCameraMatrix || other == mc.player || other.isSpectator() || !other.isAlive()) {
                continue;
            }
            if (other.distanceToSqr(mc.player) > MAX_WORLD_DISTANCE_SQ) {
                continue;
            }

            Badge main = match(mainStack);
            Badge off = match(offStack);
            if (main == null && off == null) {
                continue;
            }

            double px = Mth.lerp(partialTick, other.xo, other.getX());
            double py = Mth.lerp(partialTick, other.yo, other.getY()) + 1.05;
            double pz = Mth.lerp(partialTick, other.zo, other.getZ());
            float yawRad = (float) Math.toRadians(Mth.lerp(partialTick, other.yBodyRotO, other.yBodyRot));
            double rightX = -Math.cos(yawRad) * 0.42;
            double rightZ = -Math.sin(yawRad) * 0.42;

            boolean rightMain = other.getMainArm() == HumanoidArm.RIGHT;
            if (main != null) {
                double s = rightMain ? 1.0 : -1.0;
                drawProjectedTag(graphics, font, px + rightX * s, py, pz + rightZ * s, w, h, main);
            }
            if (off != null) {
                double s = rightMain ? -1.0 : 1.0;
                drawProjectedTag(graphics, font, px + rightX * s, py, pz + rightZ * s, w, h, off);
            }
        }
    }

    private static void drawProjectedTag(GuiGraphics graphics, Font font, double wx, double wy, double wz, int w, int h, Badge badge) {
        Vector4f clip = new Vector4f(
            (float) (wx - lastCameraPos.x),
            (float) (wy - lastCameraPos.y),
            (float) (wz - lastCameraPos.z),
            1.0f
        );
        clip.mul(LAST_VIEW_PROJ);
        if (clip.w <= 0.05f) {
            return;
        }
        float ndcX = clip.x / clip.w;
        float ndcY = clip.y / clip.w;
        if (ndcX < -1.05f || ndcX > 1.05f || ndcY < -1.05f || ndcY > 1.05f) {
            return;
        }
        int sx = Math.round((ndcX * 0.5f + 0.5f) * w);
        int sy = Math.round((1.0f - (ndcY * 0.5f + 0.5f)) * h);
        int tw = font.width(badge.label());
        int x = sx - tw / 2 - 3;
        int y = sy - 6;
        int color = badge.color();

        graphics.fill(x, y, x + tw + 6, y + 11, 0xB80B0F17);
        graphics.fill(x, y, x + tw + 6, y + 1, color);
        graphics.fill(x, y + 10, x + tw + 6, y + 11, color);
        graphics.drawString(font, badge.label(), x + 3, y + 2, color, true);
    }

    private static String normalizeText(String s) {
        String stripColors = s.replaceAll("§.", "");
        String from = "ᴀʙᴄᴅᴇꜰɢʜɪᴊᴋʟᴍɴᴏᴘǫʀsᴛᴜᴠᴡxʏᴢꜱ";
        String to   = "abcdefghijklmnopqrstuvwxyzs";
        StringBuilder out = new StringBuilder(stripColors.length());
        for (int i = 0; i < stripColors.length(); i++) {
            char c = stripColors.charAt(i);
            int idx = from.indexOf(c);
            out.append(idx >= 0 ? to.charAt(idx) : c);
        }
        return out.toString().toLowerCase(Locale.ROOT);
    }

    private static String extractRomanTier(String name) {
        String trimmed = name.replaceAll("§.", "").trim();
        if (trimmed.endsWith(" III") || trimmed.endsWith(" 3")) return "3";
        if (trimmed.endsWith(" II") || trimmed.endsWith(" 2")) return "2";
        if (trimmed.endsWith(" I") || trimmed.endsWith(" 1")) return "1";
        return "";
    }

    private static boolean hasSpeedOneOnly(String loreText) {
        return (loreText.contains("скорость i") || loreText.contains("скорость 1"))
            && !loreText.contains("скорость ii")
            && !loreText.contains("скорость iii")
            && !loreText.contains("скорость 2")
            && !loreText.contains("скорость 3");
    }

    private static boolean hasHealthStat(String loreText) {
        return loreText.contains("здоров") || loreText.contains("хп") || loreText.contains("hp");
    }

    public static Badge match(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return null;
        }
        if (!stack.is(Items.TOTEM_OF_UNDYING)) {
            return null;
        }

        String rawName = stack.getHoverName().getString();
        String tier = extractRomanTier(rawName);

        StringBuilder loreBuf = new StringBuilder();
        ItemLore lore = stack.get(DataComponents.LORE);
        if (lore != null) {
            for (Component line : lore.lines()) {
                loreBuf.append(line.getString()).append(' ');
            }
        }

        String nameText = normalizeText(rawName);
        String loreText = normalizeText(loreBuf.toString());
        String text = nameText + " " + loreText;

        // 1. Infinity / Infinite — ЗЕЛЁНЫЙ
        if (text.contains("infinity") || text.contains("infinite") || text.contains("инфинити")
                || text.contains("инфините") || text.contains("∞")
                || (loreText.contains("урон") && loreText.contains("броня") && loreText.contains("скорость") && hasHealthStat(loreText))) {
            return new Badge("infinity", "INF" + tier, 0xFF22C55E);
        }

        // 2. Stinger — КРАСНЫЙ
        if (text.contains("stinger") || text.contains("стингер") || text.contains("стингера")
                || (loreText.contains("урон") && loreText.contains("броня") && hasSpeedOneOnly(loreText))) {
            return new Badge("stinger", "STG" + tier, 0xFFEF4444);
        }

        // 3. Eternity / Enternity — РОЗОВЫЙ
        if (text.contains("eternity") || text.contains("enternity") || text.contains("этернити")
                || (loreText.contains("урон ii") && loreText.contains("броня ii") && loreText.contains("скорость ii") && !hasHealthStat(loreText))) {
            return new Badge("eternity", "ETR" + tier, 0xFFFF4DA6);
        }

        // 4. Талисман Сатиры — ГОЛУБОЙ (по имени или лору: Урон III + Спешка II)
        if (text.contains("сатир") || text.contains("satir") || text.contains("satyr")
                || (loreText.contains("урон iii") && loreText.contains("спешка ii"))) {
            return new Badge("satira", "SAT" + tier, 0xFF38BDF8);
        }

        // 5. Эпический талисман — ФИОЛЕТОВЫЙ
        if (text.contains("эпическ") || text.contains("epic")) {
            return new Badge("epic", "EPC" + tier, 0xFF9333EA);
        }

        // 6. Легендарный талисман — СИНИЙ
        if (text.contains("легендарн") || text.contains("legendary")) {
            return new Badge("legendary", "LEG" + tier, 0xFF2563EB);
        }

        // 7. Обычный талисман — СЕРЫЙ
        if (text.contains("обычный талисман") || (text.contains("обычн") && text.contains("талисман"))) {
            return new Badge("common", "CMN" + tier, 0xFF9CA3AF);
        }

        return null;
    }
}
