package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Ищет модерацию в списке игроков (Tab): по приставкам рангов и по вашему списку ников. */
public final class Staff {
    private static final String[] MARKS = {"admin", "moder", "helper", "owner", "staff", "curator", "[mod", "mod]",
            "админ", "модер", "хелпер", "помощник", "куратор", "владелец", "стажер", "стажёр"};

    private Staff() {}

    private static List<String> cache = List.of();
    private static long cachedAt;

    /** Список обновляется раз в секунду, а не в каждом кадре. */
    public static List<String> online(MinecraftClient mc) {
        if (System.currentTimeMillis() - cachedAt >= 1000) {
            cachedAt = System.currentTimeMillis();
            cache = find(mc);
        }
        return cache;
    }

    private static List<String> find(MinecraftClient mc) {
        List<String> result = new ArrayList<>();
        if (mc.getNetworkHandler() == null) return result;
        for (var entry : mc.getNetworkHandler().getPlayerList()) {
            String name = entry.getProfile().name();
            String shown = entry.getDisplayName() != null ? entry.getDisplayName().getString() : "";
            var team = entry.getScoreboardTeam();
            if (team != null) shown = team.getPrefix().getString() + " " + shown + " " + team.getSuffix().getString();
            // сам ник не проверяем, чтобы не ловить обычных игроков
            String tags = shown.replace(name, "").toLowerCase(Locale.ROOT);
            boolean staff = Config.I.staffNames.contains(name.toLowerCase(Locale.ROOT));
            for (String mark : MARKS) staff |= tags.contains(mark);
            if (staff) result.add("• " + name);
            if (result.size() >= 10) break;
        }
        return result;
    }
}
