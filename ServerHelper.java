package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Помощь на серверах: осторожный режим, ивенты из чата, таймеры. Ничего не делает за игрока. */
public final class ServerHelper {
    public static final String[] MODES = {"на FunTime и ReallyWorld", "всегда", "никогда"};
    private static final String[] EVENTS = {"аирдроп", "airdrop", "мистическ", "ивент", "метеорит", "вулкан", "маяк убийца"};
    private static final Pattern TRIPLE = Pattern.compile("(?<![\\d.])(-?\\d{1,6})[ ,;/]+(-?\\d{1,3})[ ,;/]+(-?\\d{1,6})(?![\\d.])");
    private static final List<Timer> TIMERS = new ArrayList<>();
    private static long lastAlert;
    private static int[] eventPoint;

    private record Timer(String name, long end) {}

    private ServerHelper() {}

    /** true: функции, за которые на серверах могут наказать, отключены. */
    public static boolean safe() {
        int mode = Math.floorMod(Config.I.safeMode, 3);
        if (mode != 0) return mode == 1;
        var server = MinecraftClient.getInstance().getCurrentServerEntry();
        if (server == null) return false;
        String address = server.address.toLowerCase(Locale.ROOT);
        return address.contains("funtime") || address.contains("reallyworld");
    }

    public static void chat(String message) {
        if (!Config.I.eventAlerts || message.startsWith("[NV]") || message.startsWith("§b[NV]")) return;
        String lower = message.toLowerCase(Locale.ROOT);
        boolean event = false;
        for (String word : EVENTS) event |= lower.contains(word);
        if (!event) return;
        Matcher found = TRIPLE.matcher(message);
        boolean point = found.find();
        if (point) eventPoint = new int[]{Integer.parseInt(found.group(1)), Integer.parseInt(found.group(3))};
        if (System.currentTimeMillis() - lastAlert < 5000) return;
        lastAlert = System.currentTimeMillis();
        alert(point ? "Ивент! .gps event" : "Ивент в чате");
    }

    public static int[] eventPoint() {
        return eventPoint;
    }

    private static void alert(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        Extra.notify(text);
        if (mc.player != null && mc.world != null) {
            mc.world.playSoundClient(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), SoundCategory.PLAYERS, 1f, 1.6f, false);
        }
    }

    public static void addTimer(int minutes, String name) {
        if (TIMERS.size() < 8) TIMERS.add(new Timer(name, System.currentTimeMillis() + minutes * 60_000L));
    }

    public static void clearTimers() {
        TIMERS.clear();
    }

    public static void tick() {
        var it = TIMERS.iterator();
        while (it.hasNext()) {
            Timer timer = it.next();
            if (timer.end() <= System.currentTimeMillis()) {
                it.remove();
                alert("Таймер: " + timer.name());
                NedotrogaClient.say("Таймер закончился: " + timer.name());
            }
        }
    }

    public static List<String> timerLines() {
        List<String> lines = new ArrayList<>();
        for (Timer timer : TIMERS) {
            long left = Math.max(0, (timer.end() - System.currentTimeMillis()) / 1000);
            lines.add(timer.name() + "  " + left / 60 + ":" + String.format("%02d", left % 60));
        }
        return lines;
    }
}
