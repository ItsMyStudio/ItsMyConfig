package to.itsme.itsmyconfig.util;

import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Proxy;
import java.util.regex.Pattern;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;

class IMCSerializerFontTest {
    private static final Key ICONS = Key.key("cubestory", "icons");
    private static final Key DEFAULT = Key.key("minecraft", "default");

    private static Field serverField;
    private static Object previousServer;

    @BeforeAll
    static void supplyBukkitVersionForSerializer() throws ReflectiveOperationException {
        serverField = Bukkit.class.getDeclaredField("server");
        serverField.setAccessible(true);
        previousServer = serverField.get(null);
        if (previousServer == null) {
            serverField.set(null, Proxy.newProxyInstance(Server.class.getClassLoader(), new Class<?>[]{Server.class},
                    (proxy, method, args) -> {
                        if ("getBukkitVersion".equals(method.getName())) {
                            return "1.20.4-R0.1-SNAPSHOT";
                        }
                        throw new UnsupportedOperationException(method.getName());
                    }));
        }
    }

    @AfterAll
    static void restoreBukkitServer() throws IllegalAccessException {
        serverField.set(null, previousServer);
    }

    @Test
    void preservesResolvedGlyphFontsThroughPrefixedMessageTranslation() {
        final Component packet = Component.text("$<gold>")
                .append(Component.text("coin", NamedTextColor.GREEN).font(ICONS)
                        .append(Component.text("nested", NamedTextColor.RED))
                        .append(Component.text("reset").font(DEFAULT)))
                .append(Component.text("tail</gold>"));
        final Map<String, Key> fonts = fonts(roundTrip(IMCSerializer.toMiniMessage(packet)));
        assertEquals(ICONS, fonts.get("coin"));
        assertEquals(ICONS, fonts.get("nested"));
        assertEquals(DEFAULT, fonts.get("reset"));
        assertTrue(fonts.containsKey("tail"));
        assertNull(fonts.get("tail"));
    }

    @Test
    void preservesFontFromJsonWithNamespacedPath() {
        final Component result = roundTrip(IMCSerializer.toMiniMessage(
                "{\"text\":\"$balance \", \"extra\":[{\"text\":\"icon\",\"font\":\"cubestory:gui/icons\"}]}"));
        assertEquals(Key.key("cubestory", "gui/icons"), fonts(result).get("icon"));
    }

    @Test
    void doesNotPretendToResolveCraftEngineTags() {
        assertTrue(fonts(roundTrip(IMCSerializer.toMiniMessage(Component.text("$<global:icon_coin>"))))
                .containsKey("<global:icon_coin>"));
    }

    private static Component roundTrip(final String serialized) {
        final String prefix = Strings.symbolPrefix;
        final String incognito = Strings.incognitoPrefix;
        final Pattern pattern = Strings.symbolPrefixPattern;
        Strings.setSymbolPrefix("$");
        try {
            return MiniMessage.miniMessage().deserialize(Strings.quote(Strings.parsePrefixedMessage(serialized).orElseThrow()));
        } finally {
            Strings.symbolPrefix = prefix;
            Strings.incognitoPrefix = incognito;
            Strings.symbolPrefixPattern = pattern;
        }
    }

    private static Map<String, Key> fonts(final Component component) {
        final Map<String, Key> result = new LinkedHashMap<>();
        collect(component, null, result);
        return result;
    }

    private static void collect(final Component component, final Key inherited, final Map<String, Key> result) {
        final Key font = component.font() != null ? component.font() : inherited;
        if (component instanceof TextComponent text && !text.content().isEmpty()) {
            result.put(text.content(), font);
        }
        component.children().forEach(child -> collect(child, font, result));
    }
}
