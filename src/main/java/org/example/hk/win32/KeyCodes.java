package org.example.hk.win32;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;

/** Constantes VK padrão do Windows e conversão de nomes amigáveis. */
public final class KeyCodes {
    public static final int VK_BACK = 0x08;
    public static final int VK_TAB = 0x09;
    public static final int VK_ENTER = 0x0D;
    public static final int VK_SHIFT = 0x10;
    public static final int VK_CONTROL = 0x11;
    public static final int VK_MENU = 0x12;
    public static final int VK_PAUSE = 0x13;
    public static final int VK_CAPITAL = 0x14;
    public static final int VK_ESCAPE = 0x1B;
    public static final int VK_SPACE = 0x20;
    public static final int VK_PAGEUP = 0x21;
    public static final int VK_PAGEDOWN = 0x22;
    public static final int VK_END = 0x23;
    public static final int VK_HOME = 0x24;
    public static final int VK_LEFT = 0x25;
    public static final int VK_UP = 0x26;
    public static final int VK_RIGHT = 0x27;
    public static final int VK_DOWN = 0x28;
    public static final int VK_INSERT = 0x2D;
    public static final int VK_DELETE = 0x2E;
    public static final int VK_0 = 0x30;
    public static final int VK_A = 0x41;
    public static final int VK_LWIN = 0x5B;
    public static final int VK_RWIN = 0x5C;
    public static final int VK_NUMPAD0 = 0x60;
    public static final int VK_NUMPAD9 = 0x69;
    public static final int VK_F1 = 0x70;
    public static final int VK_F12 = 0x7B;
    public static final int VK_NUMLOCK = 0x90;
    public static final int VK_SCROLL = 0x91;
    public static final int VK_LSHIFT = 0xA0;
    public static final int VK_RSHIFT = 0xA1;
    public static final int VK_LCONTROL = 0xA2;
    public static final int VK_RCONTROL = 0xA3;
    public static final int VK_LMENU = 0xA4;
    public static final int VK_RMENU = 0xA5;

    private static final Map<String, Integer> BY_NAME = new HashMap<>();
    private static final Map<Integer, String> BY_CODE = new HashMap<>();
    private static final Set<Integer> EXTENDED = Set.of(
            VK_PAGEUP, VK_PAGEDOWN, VK_END, VK_HOME, VK_LEFT, VK_UP, VK_RIGHT, VK_DOWN,
            VK_INSERT, VK_DELETE, VK_LWIN, VK_RWIN, VK_RCONTROL, VK_RMENU, VK_NUMLOCK
    );

    static {
        add("BACKSPACE", VK_BACK);
        add("BACK", VK_BACK);
        add("TAB", VK_TAB);
        add("ENTER", VK_ENTER);
        add("RETURN", VK_ENTER);
        add("SHIFT", VK_SHIFT);
        add("CTRL", VK_CONTROL);
        add("CONTROL", VK_CONTROL);
        add("ALT", VK_MENU);
        add("MENU", VK_MENU);
        add("PAUSE", VK_PAUSE);
        add("CAPSLOCK", VK_CAPITAL);
        add("ESC", VK_ESCAPE);
        add("ESCAPE", VK_ESCAPE);
        add("SPACE", VK_SPACE);
        add("PAGEUP", VK_PAGEUP);
        add("PAGEDOWN", VK_PAGEDOWN);
        add("END", VK_END);
        add("HOME", VK_HOME);
        add("LEFT", VK_LEFT);
        add("UP", VK_UP);
        add("RIGHT", VK_RIGHT);
        add("DOWN", VK_DOWN);
        add("INSERT", VK_INSERT);
        add("DELETE", VK_DELETE);
        add("WIN", VK_LWIN);
        add("LWIN", VK_LWIN);
        add("RWIN", VK_RWIN);
        add("NUMLOCK", VK_NUMLOCK);
        add("SCROLLLOCK", VK_SCROLL);
        add("LSHIFT", VK_LSHIFT);
        add("RSHIFT", VK_RSHIFT);
        add("LCONTROL", VK_LCONTROL);
        add("RCONTROL", VK_RCONTROL);
        add("LALT", VK_LMENU);
        add("RALT", VK_RMENU);

        for (int i = 0; i < 26; i++) {
            String letter = String.valueOf((char) ('A' + i));
            add(letter, VK_A + i);
            BY_CODE.put(VK_A + i, letter);
        }
        for (int i = 0; i < 10; i++) {
            String digit = String.valueOf(i);
            add(digit, VK_0 + i);
            BY_CODE.put(VK_0 + i, digit);
        }
        for (int i = 1; i <= 12; i++) {
            int vk = VK_F1 + i - 1;
            add("F" + i, vk);
            BY_CODE.put(vk, "F" + i);
        }
        for (int i = 0; i <= 9; i++) {
            int vk = VK_NUMPAD0 + i;
            add("NUM" + i, vk);
            add("NUM " + i, vk);
            add("NUMPAD" + i, vk);
            add("NUMPAD " + i, vk);
            BY_CODE.put(vk, "NUM" + i);
        }

        BY_CODE.put(VK_CONTROL, "CTRL");
        BY_CODE.put(VK_SHIFT, "SHIFT");
        BY_CODE.put(VK_MENU, "ALT");
        BY_CODE.put(VK_LWIN, "WIN");
        BY_CODE.put(VK_SPACE, "SPACE");
        BY_CODE.put(VK_ENTER, "ENTER");
    }

    private KeyCodes() {
    }

    private static void add(String name, int vk) {
        BY_NAME.put(name, vk);
    }

    public static OptionalInt vk(String name) {
        if (name == null || name.isBlank()) {
            return OptionalInt.empty();
        }
        Integer value = BY_NAME.get(name.trim().toUpperCase(Locale.ROOT));
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    /** Converte VK esquerda/direita para o VK genérico correspondente. */
    public static int normalize(int vk) {
        return switch (vk) {
            case VK_LSHIFT, VK_RSHIFT -> VK_SHIFT;
            case VK_LCONTROL, VK_RCONTROL -> VK_CONTROL;
            case VK_LMENU, VK_RMENU -> VK_MENU;
            case VK_RWIN -> VK_LWIN;
            default -> vk;
        };
    }

    public static boolean isExtended(int vk) {
        return EXTENDED.contains(vk);
    }

    public static String name(int vk) {
        return BY_CODE.getOrDefault(vk, "VK_" + Integer.toHexString(vk).toUpperCase(Locale.ROOT));
    }
}
