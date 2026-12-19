package ru.example.uhc.commands;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Проверки автодополнения и описания команд.
 * Сервер для этого не нужен: TabCompleter — обычные методы, API Paper берётся из тестового classpath.
 */
class CommandTabCompletionTest {
    @Test
    void uhcpotionFirstArgOffersOnlyStrenght() {
        UHCPotionCommand command = new UHCPotionCommand(null);

        assertEquals(List.of("strenght"), command.onTabComplete(null, null, "uhcpotion", new String[]{""}));
        assertEquals(List.of("strenght"), command.onTabComplete(null, null, "uhcpotion", new String[]{"str"}));
        assertEquals(List.of(), command.onTabComplete(null, null, "uhcpotion", new String[]{"xyz"}));
    }

    @Test
    void uhcpotionSecondArgOffersOnOff() {
        UHCPotionCommand command = new UHCPotionCommand(null);

        assertEquals(List.of("on", "off"), command.onTabComplete(null, null, "uhcpotion", new String[]{"strenght", ""}));
        assertEquals(List.of("on"), command.onTabComplete(null, null, "uhcpotion", new String[]{"strenght", "on"}));
        assertEquals(List.of(), command.onTabComplete(null, null, "uhcpotion", new String[]{"strenght", "on", ""}));
    }

    @Test
    void uhcstartOffersCounts() {
        UHCStartCommand command = new UHCStartCommand(null, null, null, null);

        assertEquals(
            List.of("1", "2", "3", "4", "5", "6", "7", "8", "9", "10"),
            command.onTabComplete(null, null, "uhcstart", new String[]{""})
        );
        assertEquals(
            List.of("2"),
            command.onTabComplete(null, null, "uhcstart", new String[]{"2"})
        );
        assertEquals(20, command.onTabComplete(null, null, "uhcstart", new String[]{"2", ""}).size());
        assertEquals(List.of("random"), command.onTabComplete(null, null, "uhcstart", new String[]{"2", "2", ""}));
        assertEquals(List.of(), command.onTabComplete(null, null, "uhcstart", new String[]{"2", "2", "x"}));
        assertEquals(List.of(), command.onTabComplete(null, null, "uhcstart", new String[]{"2", "2", "random", ""}));
    }

    @Test
    void uhcshuffleOffersCounts() {
        UHCShuffleCommand command = new UHCShuffleCommand(null);

        assertEquals(10, command.onTabComplete(null, null, "uhcshuffle", new String[]{""}).size());
        assertEquals(List.of("4"), command.onTabComplete(null, null, "uhcshuffle", new String[]{"4"}));
        assertEquals(20, command.onTabComplete(null, null, "uhcshuffle", new String[]{"4", ""}).size());
        assertEquals(List.of(), command.onTabComplete(null, null, "uhcshuffle", new String[]{"4", "3", ""}));
    }

    @Test
    void uhctotemOffersAmounts() {
        UHCTotemCommand command = new UHCTotemCommand();

        assertEquals(List.of("3"), command.onTabComplete(null, null, "uhctotem", new String[]{"3"}));
        assertEquals(8, command.onTabComplete(null, null, "uhctotem", new String[]{""}).size());
        assertEquals(List.of(), command.onTabComplete(null, null, "uhctotem", new String[]{"3", ""}));
    }

    @Test
    void pluginYmlDeclaresEveryCommand() throws Exception {
        String pluginYml;
        try (InputStream in = getClass().getResourceAsStream("/plugin.yml")) {
            assertTrue(in != null, "plugin.yml должен попасть в ресурсы сборки");
            pluginYml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }

        for (String command : Set.of("uhcstart", "uhcjoin", "uhcend", "uhctotem", "uhcpotion", "uhcshuffle")) {
            assertTrue(pluginYml.contains("  " + command + ":"), "в plugin.yml нет команды " + command);
        }
    }
}
