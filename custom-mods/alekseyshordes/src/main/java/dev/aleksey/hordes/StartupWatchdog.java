package dev.aleksey.hordes;

import com.mojang.logging.LogUtils;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

import java.util.Map;

/**
 * Debug aid for world creation hangs. If the server hasn't finished starting 45 seconds after it began,
 * this writes every thread's stack to latest.log (and repeats every 60 seconds), so a frozen
 * "Preparing spawn area" shows what it is waiting on. It does nothing once the world has loaded.
 */
@EventBusSubscriber(modid = AlekseysHordes.MODID)
public final class StartupWatchdog {
    private static final Logger LOG = LogUtils.getLogger();
    private static volatile Thread watcher;

    private StartupWatchdog() {}

    @SubscribeEvent
    public static void onAboutToStart(ServerAboutToStartEvent event) {
        stop();
        Thread t = new Thread(() -> {
            try {
                Thread.sleep(45_000);
                int round = 1;
                while (!Thread.currentThread().isInterrupted()) {
                    dump(round++);
                    Thread.sleep(60_000);
                }
            } catch (InterruptedException ignored) {
            }
        }, "AlekseysHordes-StartupWatchdog");
        t.setDaemon(true);
        watcher = t;
        t.start();
    }

    @SubscribeEvent
    public static void onStarted(ServerStartedEvent event) {
        stop();
    }

    @SubscribeEvent
    public static void onStopped(ServerStoppedEvent event) {
        stop();
    }

    private static void stop() {
        Thread t = watcher;
        watcher = null;
        if (t != null) t.interrupt();
    }

    private static void dump(int round) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n===== ALEKSEYSHORDES STARTUP WATCHDOG: world still loading, thread dump #").append(round).append(" =====\n");
        for (Map.Entry<Thread, StackTraceElement[]> e : Thread.getAllStackTraces().entrySet()) {
            Thread th = e.getKey();
            StackTraceElement[] st = e.getValue();
            if (st.length == 0) continue;
            String name = th.getName();
            boolean interesting = name.contains("Server") || name.contains("Worker") || name.contains("Render")
                    || name.contains("Main") || name.contains("Chunk") || name.contains("IO");
            if (!interesting) continue;
            sb.append("\"").append(name).append("\" ").append(th.getState()).append('\n');
            for (int i = 0; i < Math.min(st.length, 60); i++) sb.append("    at ").append(st[i]).append('\n');
        }
        sb.append("===== END WATCHDOG DUMP #").append(round).append(" =====");
        LOG.warn(sb.toString());
    }
}
