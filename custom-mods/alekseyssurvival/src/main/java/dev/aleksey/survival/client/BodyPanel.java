package dev.aleksey.survival.client;

import dev.aleksey.survival.bars.Stress;
import dev.aleksey.survival.body.Body;
import dev.aleksey.survival.body.BodyPart;
import dev.aleksey.survival.med.Carried;
import dev.aleksey.survival.med.Med;
import dev.aleksey.survival.med.MedItems;
import dev.aleksey.survival.med.Need;
import dev.aleksey.survival.med.Treatment;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The body tab: the figure on the left, a line for every part and for infection, stress and pain, and under them the
 * medicine you carry for the line you clicked. The best one has a frame; you pick.
 */
final class BodyPanel {
    static final int HEIGHT = 149;
    private static final int LINE = 9, PARTS = BodyPart.values().length, INFECTION = PARTS, STRESS = PARTS + 1, PAIN = PARTS + 2, MEDS_Y = 107, SCALE = 3;

    private final Player player;
    /** The clicked line: a part, INFECTION, STRESS or PAIN; -1 = none yet. */
    private int chosen = -1;
    private int x, y, figureX, figureY;

    BodyPanel(Player player) { this.player = player; }

    /** Upper left corners of the lines and of the figure. */
    void at(int x, int y, int figureX, int figureY) {
        this.x = x;
        this.y = y;
        this.figureX = figureX;
        this.figureY = figureY;
    }

    private static List<Need> needs(int line) {
        List<Need> out = new ArrayList<>();
        if (line == INFECTION && ClientBody.get("infection") > 0) out.add(Need.INFECTION);
        if (line == STRESS && ClientBody.get("stress") > 0) out.add(Need.STRESS);
        if (line == PAIN && ClientBody.get("concussion") > 0) out.add(Need.CONCUSSION);
        if (line == PAIN && ClientBody.get("pain") > 0) out.add(Need.PAIN);
        if (line < 0 || line >= PARTS) return out;
        int[] v = ClientBody.part(BodyPart.values()[line]);
        for (Need n : Need.values()) if (n.on(v[0], v[1], v[2] == 1, v[3] > 0)) out.add(n);
        return out;
    }

    /** The line with the worst thing wrong, until one is clicked. */
    private int line() {
        if (chosen >= 0) return chosen;
        int worst = -1, rank = 99;
        for (int i = 0; i <= PAIN; i++) for (Need n : needs(i)) if (n.ordinal() < rank) { rank = n.ordinal(); worst = i; }
        return worst;
    }

    private static List<Med> meds(int line) { return List.copyOf(needs(line).stream().flatMap(n -> n.meds.stream()).collect(Collectors.toCollection(LinkedHashSet::new))); }

    private static ItemStack stack(Med med, int count) { return new ItemStack(MedItems.MEDS.get(med).get(), count); }

    void draw(GuiGraphics g, int mx, int my) {
        BodyHud.figure(g, figureX, figureY, SCALE);
        int line = line();
        for (int i = 0; i <= PAIN; i++) {
            int ly = lineY(i);
            boolean hover = mx >= x && mx < x + 162 && my >= ly && my < ly + LINE;
            if (i == line) g.fill(x, ly, x + 162, ly + LINE, 0x40B9A46A);
            else if (hover) g.fill(x, ly, x + 162, ly + LINE, Look.HOVER);
            int percent = i == INFECTION ? ClientBody.get("infection") : i == STRESS ? ClientBody.get("stress") : i == PAIN ? ClientBody.get("pain") : ClientBody.part(BodyPart.values()[i])[0];
            boolean bad = i >= PARTS;
            Component name = i == INFECTION ? word(Need.INFECTION) : i == STRESS ? word(Need.STRESS) : i == PAIN ? word(Need.PAIN) : BodyPart.values()[i].title();
            Look.label(g, name, x + 3, ly + 2, Look.TEXT);
            float share = Mth.clamp(percent / (i == STRESS ? (float) Stress.MAX : 100f), 0, 1), health = bad ? 1 - share : share;
            g.fill(x + 46, ly + 3, x + 90, ly + 7, 0xFF000000);
            g.fill(x + 46, ly + 3, x + 46 + Math.round(44 * share), ly + 7, health > 0.7f ? 0xFF7F9A80 : health > 0.35f ? 0xFFC8963C : 0xFFC04038);
            Look.label(g, Component.literal(percent + (i == STRESS ? "" : "%")), x + 93, ly + 2, Look.DIM);
            if (i == INFECTION && ClientBody.get("immune") < 100) Look.label(g, Component.translatable("hud.alekseyssurvival.immune", ClientBody.get("immune")), x + 115, ly + 2, Look.BAD);
            if (i == STRESS && !ClientBody.text("calm").isEmpty()) Look.label(g, Component.literal("▼ ").append(Component.translatable("hud.alekseyssurvival.calm." + ClientBody.text("calm"))), x + 115, ly + 2, Look.DIM);
            if (i == PAIN && ClientBody.get("concussion") > 0) Look.label(g, word(Need.CONCUSSION), x + 115, ly + 2, Look.BAD);
            else if (i == PAIN && ClientBody.is("painkiller")) Look.label(g, Component.translatable("screen.alekseyssurvival.numb", ClientBody.get("numb")), x + 115, ly + 2, Look.DIM);
            if (bad) continue;
            Component wrong = Component.literal("");
            for (Need n : needs(i)) if (n != Need.HURT) wrong = wrong.getString().isEmpty() ? word(n) : wrong.copy().append(", ").append(word(n));
            if (wrong.getString().isEmpty() && percent < Body.BAD) wrong = Component.translatable("screen.alekseyssurvival.bad");
            Look.label(g, wrong, x + 115, ly + 2, Look.BAD);
        }
        if (line < 0) {
            Look.label(g, Component.translatable("screen.alekseyssurvival.fine"), x + 3, y + MEDS_Y - 9, Look.DIM);
            return;
        }
        Map<Med, Integer> carried = Carried.count(player, true);
        List<Med> fitting = meds(line), have = fitting.stream().filter(carried::containsKey).toList();
        if (fitting.isEmpty()) {
            Look.label(g, Component.translatable("screen.alekseyssurvival.fine"), x + 3, y + MEDS_Y - 9, Look.DIM);
        } else if (have.isEmpty()) {
            String look = fitting.stream().limit(3).map(m -> stack(m, 1).getHoverName().getString()).collect(Collectors.joining(", "));
            int ly = y + MEDS_Y - 9;
            for (var part : Minecraft.getInstance().font.split(Component.translatable("screen.alekseyssurvival.none", look), 205)) {
                g.pose().pushPose();
                g.pose().translate(x + 3, ly, 0);
                g.pose().scale(0.75f, 0.75f, 1);
                g.drawString(Minecraft.getInstance().font, part, 0, 0, Look.DIM, false);
                g.pose().popPose();
                ly += 8;
            }
        } else {
            Component name = line >= PARTS ? word(needs(line).getFirst()) : BodyPart.values()[line].title();
            String wrong = needs(line).stream().map(n -> word(n).getString()).collect(Collectors.joining(", "));
            Look.label(g, line >= PARTS ? name : Component.translatable("screen.alekseyssurvival.use", name, wrong), x + 3, y + MEDS_Y - 9, Look.TEXT);
            Med best = have.stream().filter(m -> !waiting(m)).findFirst().orElse(null);
            for (int i = 0; i < have.size(); i++) {
                int cx = x + i % 9 * Look.CELL, cy = y + MEDS_Y + i / 9 * Look.CELL;
                Look.cell(g, cx, cy, Look.CELL, Look.CELL);
                Look.item(g, stack(have.get(i), carried.get(have.get(i))), cx, cy, Look.CELL, Look.CELL, false);
                if (have.get(i) == best) g.renderOutline(cx, cy, Look.CELL, Look.CELL, Look.ACCENT);
                if (Treatment.Show.now.is(MedItems.MEDS.get(have.get(i)).get())) g.fill(cx + 1, cy + 1, cx + 17, cy + 17, Look.FITS);
            }
        }
    }

    private boolean waiting(Med m) { return player.getCooldowns().isOnCooldown(MedItems.MEDS.get(m).get()); }

    private static Component word(Need n) { return Component.translatable("screen.alekseyssurvival.need." + n.id); }

    private int lineY(int i) { return y + i * LINE + (i >= PARTS ? 3 : 0); }

    /** The medicine under the mouse, or null. */
    private Med med(double mx, double my) {
        int cx = Mth.floor((mx - x) / Look.CELL), cy = Mth.floor((my - y - MEDS_Y) / Look.CELL);
        if (cx < 0 || cx > 8 || cy < 0) return null;
        Map<Med, Integer> carried = Carried.count(player, true);
        List<Med> have = meds(line()).stream().filter(carried::containsKey).toList();
        return cy * 9 + cx < have.size() ? have.get(cy * 9 + cx) : null;
    }

    void tooltip(GuiGraphics g, int mx, int my) {
        Med med = med(mx, my);
        if (med != null) g.renderTooltip(Minecraft.getInstance().font, stack(med, 1), mx, my);
        if (med != null || mx < x || mx >= x + 162) return;
        for (int i = 0; i <= PAIN; i++) {
            if (my < lineY(i) || my >= lineY(i) + LINE) continue;
            Component what = i == INFECTION ? Component.translatable("screen.alekseyssurvival.about.infection", ClientBody.get("immune"))
                    : i == STRESS ? Component.translatable("screen.alekseyssurvival.about.stress")
                    : i == PAIN ? Component.translatable("screen.alekseyssurvival.about.pain")
                    : ClientBody.part(BodyPart.values()[i])[3] > 0 ? BodyHud.burn(BodyPart.values()[i]) : ClientBody.trouble(BodyPart.values()[i]) > 0 ? BodyHud.effect(BodyPart.values()[i]) : null;
            if (what != null) g.renderTooltip(Minecraft.getInstance().font, Minecraft.getInstance().font.split(what, 190), mx, my);
        }
    }

    boolean click(double mx, double my) {
        Med med = med(mx, my);
        if (med != null) {
            PacketDistributor.sendToServer(new Treatment.Request(med.ordinal(), line() < PARTS ? line() : -1));
            return true;
        }
        for (int i = 0; i <= PAIN; i++) {
            boolean on = mx >= x && mx < x + 162 && my >= lineY(i) && my < lineY(i) + LINE;
            if (i < PARTS) {
                int[] r = BodyHud.FIGURE[i];
                on |= mx >= figureX + r[0] * SCALE && mx < figureX + (r[0] + r[2]) * SCALE && my >= figureY + r[1] * SCALE && my < figureY + (r[1] + r[3]) * SCALE;
            }
            if (!on) continue;
            chosen = i;
            return true;
        }
        return false;
    }

    /** Middle of a line or a medicine, for the pictures test. */
    int[] spot(String kind, int n) { return kind.equals("line") ? new int[] {x + 20, lineY(n) + 5} : new int[] {x + n % 9 * Look.CELL + 9, y + MEDS_Y + n / 9 * Look.CELL + 9}; }
}
