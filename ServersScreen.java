package ru.nedotroga.nv;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.gui.screen.multiplayer.ConnectScreen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.client.network.ServerAddress;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.ServerList;
import net.minecraft.text.Style;
import net.minecraft.text.StyleSpriteSource;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** Выбор сервера в консольном стиле: крупные плитки в ряд. */
public class ServersScreen extends Screen {
    /** Обычный список, который открыт намеренно и не заменяется. */
    static Screen vanilla;
    private static final Style FONT = Style.EMPTY.withFont(new StyleSpriteSource.Font(Identifier.of("nedotroga_nv", "ui")));
    private static final int[] TILE_COLORS = {0xFF2D5BD0, 0xFF7B3FD0, 0xFFD0467A, 0xFF1F9C8A, 0xFFD07A2D, 0xFF4560A8};
    private final List<ServerInfo> servers = new ArrayList<>();
    private int selected;
    private float shown;
    private long lastFrame;

    public ServersScreen() {
        super(Text.literal("Серверы"));
    }

    /** Заменяет стандартный экран «Сетевая игра». */
    static void replace(MinecraftClient mc) {
        if (Config.I.ps5Servers && mc.currentScreen instanceof MultiplayerScreen && mc.currentScreen != vanilla) {
            mc.setScreen(new ServersScreen());
        }
    }

    @Override
    protected void init() {
        servers.clear();
        ServerList list = new ServerList(client);
        list.loadFile();
        for (int i = 0; i < list.size(); i++) servers.add(list.get(i));
        selected = Math.max(0, Math.min(selected, servers.size() - 1));
    }

    private void text(DrawContext g, String value, float x, float y, float size, int color) {
        g.getMatrices().pushMatrix();
        g.getMatrices().translate(x, y);
        g.getMatrices().scale(size, size);
        g.drawText(textRenderer, Text.literal(value).setStyle(FONT), 0, 0, color, false);
        g.getMatrices().popMatrix();
    }

    private int textWidth(String value) {
        return textRenderer.getWidth(Text.literal(value).setStyle(FONT));
    }

    @Override
    public void renderBackground(DrawContext g, int mouseX, int mouseY, float delta) {
        if (Config.I.newYear) {
            Festive.scene(g, width, height);
            g.fillGradient(0, 0, width, height, 0x90020714, 0x30020714); // затемнение, чтобы читался текст
            return;
        }
        g.fillGradient(0, 0, width, height, 0xFF030A22, 0xFF12357E);
        long t = System.currentTimeMillis() / 50;
        for (int i = 0; i < 50; i++) {
            int x = (int) ((i * 97 + t / (1 + i % 3)) % Math.max(1, width));
            int y = height - (int) ((i * 53 + t / (2 + i % 4)) % Math.max(1, height));
            Ui.round(g, x, y, 2, 2, 1, 0x50BFD8FF);
        }
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        long now = System.nanoTime();
        float seconds = lastFrame == 0 ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        shown += (selected - shown) * (1 - (float) Math.exp(-seconds * 12));

        text(g, "Серверы", 24, 18, 1.6f, 0xFFFFFFFF);
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        text(g, time, width - 24 - textWidth(time), 20, 1f, 0xFFFFFFFF);

        float baseX = width * 0.18f, y = height * 0.28f;
        for (int i = 0; i < servers.size(); i++) {
            float focus = Math.max(0, 1 - Math.abs(i - shown));
            float size = 62 + 26 * focus;
            float x = baseX + (i - shown) * 74 + (i > shown ? 26 : 0);
            if (x > width || x + size < 0) continue;
            if (i == selected) Ui.round(g, x - 2, y - 2, size + 4, size + 4, 12, 0xFFFFFFFF);
            Ui.round(g, x, y, size, size, 10, TILE_COLORS[i % TILE_COLORS.length]);
            String name = servers.get(i).name;
            String letter = name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase();
            text(g, letter, x + size / 2 - textWidth(letter) * 1.5f, y + size / 2 - 14, 3f, 0xFFFFFFFF);
        }
        if (servers.isEmpty()) {
            text(g, "Список пуст. Добавьте сервер через «Обычный список».", 24, height * 0.4f, 1f, 0xFFDCE6FF);
        } else {
            ServerInfo info = servers.get(selected);
            text(g, info.name, baseX, y + 100, 1.8f, 0xFFFFFFFF);
            text(g, info.address, baseX, y + 120, 1f, 0xFFA9C0F0);
            button(g, 0, "Играть", mouseX, mouseY);
        }
        button(g, 1, "Обычный список", mouseX, mouseY);
        button(g, 2, "Назад", mouseX, mouseY);
        if (Config.I.newYear) {
            Festive.garland(g, 0, 0, width);
            text(g, Festive.countdown(), 24, 36, 1f, 0xFFFFE6A8);
        }
        text(g, "Стрелки: выбор    Enter: играть    Esc: назад", 24, height - 14, 1f, 0xFF8FA6D8);
    }

    private int buttonX(int i) {
        return 24 + i * 106;
    }

    private void button(DrawContext g, int i, String label, int mouseX, int mouseY) {
        int x = buttonX(i), y = height - 44;
        boolean over = mouseX >= x && mouseX < x + 100 && mouseY >= y && mouseY < y + 22;
        Ui.round(g, x, y, 100, 22, 11, over || i == 0 ? 0xFFFFFFFF : 0x40FFFFFF);
        text(g, label, x + 50 - textWidth(label) / 2f, y + 6, 1f, over || i == 0 ? 0xFF0A1A44 : 0xFFFFFFFF);
    }

    private void play() {
        if (servers.isEmpty()) return;
        ServerInfo info = servers.get(selected);
        ConnectScreen.connect(this, client, ServerAddress.parse(info.address), info, false, null);
    }

    private void move(int step) {
        if (!servers.isEmpty()) selected = Math.max(0, Math.min(servers.size() - 1, selected + step));
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x(), my = click.y();
        if (my >= height - 44 && my < height - 22) {
            if (mx >= buttonX(0) && mx < buttonX(0) + 100) play();
            else if (mx >= buttonX(1) && mx < buttonX(1) + 100) {
                vanilla = new MultiplayerScreen(new TitleScreen());
                client.setScreen(vanilla);
            } else if (mx >= buttonX(2) && mx < buttonX(2) + 100) close();
            return true;
        }
        float baseX = width * 0.18f, y = height * 0.28f;
        for (int i = 0; i < servers.size(); i++) {
            float x = baseX + (i - shown) * 74 + (i > shown ? 26 : 0);
            if (mx >= x && mx < x + 70 && my >= y && my < y + 90) {
                if (i == selected && doubled) play();
                selected = i;
                return true;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        move(-(int) Math.signum(vertical));
        return true;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        switch (input.getKeycode()) {
            case GLFW.GLFW_KEY_LEFT -> move(-1);
            case GLFW.GLFW_KEY_RIGHT -> move(1);
            case GLFW.GLFW_KEY_ENTER -> play();
            default -> {
                return super.keyPressed(input);
            }
        }
        return true;
    }

    @Override
    public void close() {
        client.setScreen(new TitleScreen());
    }
}
