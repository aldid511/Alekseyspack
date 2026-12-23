package dev.aleksey.hordes.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.logging.LogUtils;
import dev.aleksey.hordes.AlekseysHordes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.lwjgl.glfw.GLFW;

/**
 * The pack's key defaults, applied once per install so existing options.txt files get them too:
 * TaCZ interact moves to F and swap-offhand (vanilla F) to Caps Lock. Keys the player has rebound stay.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID, value = Dist.CLIENT)
public final class DefaultKeys {
    private static boolean done;

    private DefaultKeys() {}

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (done) return;
        done = true;
        Path marker = FMLPaths.CONFIGDIR.get().resolve("alekseyshordes-keys-v1.txt");
        if (Files.exists(marker)) return;
        Options options = Minecraft.getInstance().options;
        KeyMapping interact = null;
        for (KeyMapping mapping : options.keyMappings) {
            if (mapping.getName().equals("key.tacz.interact.desc")) interact = mapping;
        }
        if (interact == null) return; // no TaCZ
        InputConstants.Key f = InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_F);
        if (interact.isDefault()) {
            if (options.keySwapOffhand.getKey().equals(f)) {
                options.keySwapOffhand.setKey(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_CAPS_LOCK));
            }
            interact.setKey(f);
            KeyMapping.resetMapping();
            options.save();
        }
        try {
            Files.writeString(marker, "Default keys applied. Delete this file to apply them again.\n");
        } catch (IOException e) {
            LogUtils.getLogger().warn("Could not write {}", marker, e);
        }
    }
}
