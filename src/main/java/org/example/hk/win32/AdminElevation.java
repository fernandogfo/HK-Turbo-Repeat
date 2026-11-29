package org.example.hk.win32;

import com.sun.jna.LastErrorException;
import com.sun.jna.Native;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.platform.win32.Advapi32;
import com.sun.jna.platform.win32.Advapi32Util;
import com.sun.jna.platform.win32.Kernel32;
import com.sun.jna.platform.win32.Shell32;
import com.sun.jna.platform.win32.WinBase;
import com.sun.jna.platform.win32.WinDef;
import com.sun.jna.platform.win32.WinNT;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.win32.W32APIOptions;
import org.example.hk.util.Log;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Verifica e solicita elevação UAC no Windows. */
public final class AdminElevation {
    private static final int SW_SHOWNORMAL = 1;
    private static final int SEE_MASK_NOCLOSEPROCESS = 0x00000040;
    private static final int ERROR_CANCELLED = 1223;
    private static final int TOKEN_ELEVATION = 20;

    private AdminElevation() {
    }

    public static boolean isProcessElevated() {
        if (!Platform.isWindows()) {
            return true;
        }
        WinNT.HANDLEByReference tokenRef = new WinNT.HANDLEByReference();
        WinNT.HANDLE process = Kernel32.INSTANCE.GetCurrentProcess();
        boolean opened = Advapi32.INSTANCE.OpenProcessToken(process, WinNT.TOKEN_QUERY, tokenRef);
        if (!opened) {
            Log.warn("Não foi possível consultar o token de elevação: " + Native.getLastError());
            return false;
        }
        try {
            WinNT.TOKEN_ELEVATION elevation = new WinNT.TOKEN_ELEVATION();
            IntByReference size = new IntByReference();
            boolean ok = Advapi32.INSTANCE.GetTokenInformation(
                    tokenRef.getValue(),
                    TOKEN_ELEVATION,
                    elevation,
                    elevation.size(),
                    size
            );
            if (ok) {
                elevation.read();
                return elevation.TokenIsElevated != 0;
            }
        } finally {
            Kernel32.INSTANCE.CloseHandle(tokenRef.getValue());
        }

        try {
            return Advapi32Util.isCurrentProcessElevated();
        } catch (RuntimeException exception) {
            Log.warn("Falha ao verificar elevação por Advapi32Util: " + exception.getMessage());
            return false;
        }
    }

    public static boolean relaunchElevated(List<String> appArgs) {
        if (!Platform.isWindows()) {
            return false;
        }
        Command command = currentCommand(appArgs);
        String parameters = buildParameters(command.args());
        String directory = Path.of("").toAbsolutePath().normalize().toString();

        ShellExecuteExInfo info = new ShellExecuteExInfo();
        info.cbSize = Native.getNativeSize(ShellExecuteExInfo.class, null);
        info.fMask = SEE_MASK_NOCLOSEPROCESS;
        info.hwnd = null;
        info.lpVerb = "runas";
        info.lpFile = command.file();
        info.lpParameters = parameters;
        info.lpDirectory = directory;
        info.nShow = SW_SHOWNORMAL;
        info.write();

        boolean ok = Shell32Ex.INSTANCE.ShellExecuteEx(info);
        info.read();
        if (!ok) {
            int error = Native.getLastError();
            if (error == ERROR_CANCELLED) {
                Log.warn("Elevação UAC negada pelo usuário.");
            } else {
                Log.warn("Falha ao solicitar elevação UAC. Código: " + error + " | file=" + command.file() + " | params=" + parameters);
            }
            return false;
        }
        closeHandle(info.hProcess);
        Log.always("Processo relançado como administrador.");
        return true;
    }

    private static void closeHandle(WinNT.HANDLE handle) {
        if (handle != null && !WinBase.INVALID_HANDLE_VALUE.equals(handle)) {
            Kernel32.INSTANCE.CloseHandle(handle);
        }
    }

    private static Command currentCommand(List<String> appArgs) {
        String command = ProcessHandle.current().info().command().orElse("").trim();
        if (command.toLowerCase().endsWith(".exe") && !isJavaExecutable(command)) {
            return new Command(Path.of(command).toAbsolutePath().normalize().toString(), new ArrayList<>(appArgs));
        }

        String sunCommand = System.getProperty("sun.java.command", "").trim();
        if (!sunCommand.isEmpty()) {
            String first = sunCommand.split("\\s+", 2)[0];
            Path jar = Path.of(first);
            if (first.toLowerCase().endsWith(".jar") && Files.isRegularFile(jar)) {
                List<String> args = new ArrayList<>();
                args.add("--enable-native-access=ALL-UNNAMED");
                args.add("-jar");
                args.add(jar.toAbsolutePath().normalize().toString());
                args.addAll(appArgs);
                return new Command(javaCommand(), args);
            }
        }

        String classPath = System.getProperty("java.class.path", "");
        String mainClass = mainClassName(sunCommand);
        List<String> args = new ArrayList<>();
        args.add("--enable-native-access=ALL-UNNAMED");
        if (!classPath.isBlank()) {
            args.add("-cp");
            args.add(classPath);
        }
        args.add(mainClass);
        args.addAll(appArgs);
        return new Command(javaCommand(), args);
    }

    private static boolean isJavaExecutable(String command) {
        String name = Path.of(command).getFileName().toString().toLowerCase(Locale.ROOT);
        return name.equals("java.exe") || name.equals("javaw.exe");
    }

    private static String mainClassName(String command) {
        if (!command.isBlank()) {
            String first = command.split("\\s+", 2)[0];
            if (!first.toLowerCase().endsWith(".jar")) {
                return first;
            }
        }
        return "org.example.Main";
    }

    private static String javaCommand() {
        String javaHome = System.getProperty("java.home");
        if (javaHome != null && !javaHome.isBlank()) {
            Path javaw = Path.of(javaHome, "bin", "javaw.exe");
            if (Files.isRegularFile(javaw)) {
                return javaw.toAbsolutePath().normalize().toString();
            }
            Path java = Path.of(javaHome, "bin", "java.exe");
            if (Files.isRegularFile(java)) {
                return java.toAbsolutePath().normalize().toString();
            }
        }
        return "javaw.exe";
    }

    static String buildParameters(List<String> args) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < args.size(); i++) {
            if (i > 0) {
                sb.append(' ');
            }
            sb.append(quoteWindowsArg(args.get(i)));
        }
        return sb.toString();
    }

    private static String quoteWindowsArg(String arg) {
        if (arg == null || arg.isEmpty()) {
            return "\"\"";
        }
        boolean needsQuotes = arg.chars().anyMatch(ch -> Character.isWhitespace(ch) || ch == '"');
        if (!needsQuotes) {
            return arg;
        }
        StringBuilder sb = new StringBuilder("\"");
        int backslashes = 0;
        for (int i = 0; i < arg.length(); i++) {
            char ch = arg.charAt(i);
            if (ch == '\\') {
                backslashes++;
            } else if (ch == '"') {
                sb.append("\\".repeat(backslashes * 2 + 1));
                sb.append('"');
                backslashes = 0;
            } else {
                sb.append("\\".repeat(backslashes));
                sb.append(ch);
                backslashes = 0;
            }
        }
        sb.append("\\".repeat(backslashes * 2));
        sb.append('"');
        return sb.toString();
    }

    private record Command(String file, List<String> args) {
    }

    private interface Shell32Ex extends Shell32 {
        Shell32Ex INSTANCE = Native.load("shell32", Shell32Ex.class, W32APIOptions.DEFAULT_OPTIONS);

        boolean ShellExecuteEx(ShellExecuteExInfo lpExecInfo) throws LastErrorException;
    }

    public static final class ShellExecuteExInfo extends com.sun.jna.Structure {
        public int cbSize;
        public int fMask;
        public WinDef.HWND hwnd;
        public String lpVerb;
        public String lpFile;
        public String lpParameters;
        public String lpDirectory;
        public int nShow;
        public WinNT.HANDLE hInstApp;
        public Pointer lpIDList;
        public String lpClass;
        public WinNT.HANDLE hkeyClass;
        public int dwHotKey;
        public WinNT.HANDLE hMonitor;
        public WinNT.HANDLE hProcess;

        @Override
        protected List<String> getFieldOrder() {
            return List.of(
                    "cbSize", "fMask", "hwnd", "lpVerb", "lpFile", "lpParameters", "lpDirectory",
                    "nShow", "hInstApp", "lpIDList", "lpClass", "hkeyClass", "dwHotKey", "hMonitor", "hProcess"
            );
        }
    }
}
