package com.lamian.serverlang.console;

import com.lamian.serverlang.ServerLang;

import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * One-shot diagnostics for the Windows console.
 *
 * <p>Windows is the only platform where localizing the console can backfire for reasons the mod
 * cannot fix itself: the console code page and the byte encoding the JVM writes to {@code
 * System.out} must agree, and the console window must use a font that actually has CJK glyphs.
 * The first is detectable, the second is not, so this class only reports and never changes
 * anything.
 *
 * <p>Everything is best effort: any failure is swallowed, and no output is produced off Windows.
 */
public final class WindowsConsoleCheck {
    /** Internal hook so the check can be exercised on a non-Windows build machine. */
    private static final String FORCE_WINDOWS = "serverlang.debug.forceWindows";
    private static final String DEBUG_CODEPAGE = "serverlang.debug.codepage";
    private static final String DEBUG_ENCODING = "serverlang.debug.stdoutEncoding";

    private static final String DOC_HINT =
            "see docs/WINDOWS.md (garbled text: encoding mismatch; boxes or ??? instead of Chinese: console font has no CJK glyphs)";

    private WindowsConsoleCheck() {}

    /** Runs the check once. Never throws. */
    public static void run() {
        try {
            if (!isWindows()) {
                return;
            }
            int codepage = resolveCodepage();
            if (codepage <= 0) {
                // Could not read the code page; saying nothing is better than guessing.
                return;
            }
            String encoding = resolveStdoutEncoding();
            ServerLang.LOGGER.info(
                    "ServerLang: Windows console detected (code page {}, JVM writes {}). If Chinese looks wrong, {}",
                    codepage,
                    encoding,
                    DOC_HINT);
            String advice = mismatchAdvice(codepage, encoding);
            if (advice != null) {
                ServerLang.LOGGER.warn("ServerLang: {}", advice);
            }
        } catch (Throwable ignored) {
            // Diagnostics must never interfere with startup.
        }
    }

    /**
     * Compares the active console code page with the charset the JVM uses for {@code System.out}.
     *
     * @return an actionable one-line message when the two cannot render Chinese together, otherwise
     *     {@code null}
     */
    static String mismatchAdvice(int codepage, String jvmEncoding) {
        boolean jvmUtf8 = isUtf8(jvmEncoding);
        if (codepage == 65001) {
            if (!jvmUtf8) {
                return "console code page is 65001 (UTF-8) but the JVM writes "
                        + jvmEncoding
                        + "; add -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8, or drop chcp 65001";
            }
            return null;
        }
        if (isCjkCodepage(codepage)) {
            if (jvmUtf8) {
                return "console code page is "
                        + codepage
                        + " but the JVM writes UTF-8, so Chinese will be mojibake; run `chcp 65001` first, or add -Dstdout.encoding=GBK -Dstderr.encoding=GBK";
            }
            return null;
        }
        return "console code page "
                + codepage
                + " cannot render Chinese at all; run `chcp 65001` and add -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8, and switch the console font to a TrueType CJK font (新宋体) or use Windows Terminal";
    }

    private static boolean isWindows() {
        if (Boolean.getBoolean(FORCE_WINDOWS)) {
            return true;
        }
        String os = System.getProperty("os.name", "");
        return os.toLowerCase(Locale.ROOT).startsWith("windows");
    }

    private static boolean isUtf8(String encoding) {
        return encoding != null && encoding.toUpperCase(Locale.ROOT).replace("_", "-").startsWith("UTF-8");
    }

    private static boolean isCjkCodepage(int codepage) {
        // 936 simplified Chinese, 950 traditional Chinese, 932 Japanese, 949 Korean, 54936 GB18030.
        return codepage == 936 || codepage == 950 || codepage == 932 || codepage == 949 || codepage == 54936;
    }

    /** Reads the active console code page, or {@code -1} when it cannot be determined. */
    private static int resolveCodepage() {
        String forced = System.getProperty(DEBUG_CODEPAGE);
        if (forced != null) {
            return parseInt(forced);
        }
        Process process = null;
        try {
            process = new ProcessBuilder("cmd", "/c", "chcp").redirectErrorStream(true).start();
            String line;
            try (InputStream in = process.getInputStream()) {
                // chcp prints only ASCII digits around its label, so ISO-8859-1 keeps them intact
                // even when the label itself is localized.
                line = new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
            }
            if (!process.waitFor(3, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return -1;
            }
            int digitsStart = -1;
            for (int i = 0; i < line.length(); i++) {
                char c = line.charAt(i);
                if (c >= '0' && c <= '9') {
                    if (digitsStart < 0) {
                        digitsStart = i;
                    }
                } else if (digitsStart >= 0) {
                    return parseInt(line.substring(digitsStart, i));
                }
            }
            return digitsStart >= 0 ? parseInt(line.substring(digitsStart)) : -1;
        } catch (Throwable ignored) {
            return -1;
        } finally {
            if (process != null && process.isAlive()) {
                process.destroyForcibly();
            }
        }
    }

    /** The charset the JVM actually uses for {@code System.out}. */
    private static String resolveStdoutEncoding() {
        String forced = System.getProperty(DEBUG_ENCODING);
        if (forced != null) {
            return forced;
        }
        // JDK 19+ exposes stdout.encoding; JDK 17 only had the sun.* variant.
        String encoding = System.getProperty("stdout.encoding");
        if (encoding == null || encoding.isBlank()) {
            encoding = System.getProperty("sun.stdout.encoding");
        }
        if (encoding == null || encoding.isBlank()) {
            Charset charset = Charset.defaultCharset();
            encoding = charset.name();
        }
        return encoding;
    }

    private static int parseInt(String value) {
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}