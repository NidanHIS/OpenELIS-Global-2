package org.openelisglobal.sample.util;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.regex.Pattern;
import org.openelisglobal.common.log.LogEvent;

/**
 * NIDAN daily sample number conversions.
 *
 * <ul>
 * <li>Stored AUTO: {@code YYMMDDxxxx} — 10 digits (e.g.
 * {@code 2609160001}).</li>
 * <li>Display AUTO: {@code xxxx} — 4 digits (e.g. {@code 0001}).</li>
 * <li>Manual: exactly 5 digits (e.g. {@code 00001}), stored verbatim.</li>
 * </ul>
 *
 * The three shapes never overlap, so a manual number can never be mistaken for
 * an AUTO number by validation, analyzer lookup or display.
 *
 * No Spring, no DB. Every method is null-safe and fail-closed on exceptions.
 */
public final class SampleNumberUtil {

    public static final int LOOKBACK_CALENDAR_DAYS = 3;
    public static final String TYPE_AUTO = "AUTO";
    public static final String TYPE_MANUAL = "MANUAL";

    private static final Pattern STORED_AUTO_PATTERN = Pattern.compile("^\\d{10}$");
    private static final Pattern DISPLAY_FORMAT_PATTERN = Pattern.compile("^\\d{4}$");
    private static final Pattern MANUAL_FORMAT_PATTERN = Pattern.compile("^\\d{5}$");

    private SampleNumberUtil() {
    }

    public static String toDisplay(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return raw;
        }
        try {
            String trimmed = raw.trim();
            if (STORED_AUTO_PATTERN.matcher(trimmed).matches()) {
                return trimmed.substring(6);
            }
        } catch (Exception e) {
            LogEvent.logError("SampleNumberUtil", "toDisplay", e.toString());
        }
        return raw;
    }

    public static String toStorage(String display) {
        return toStorage(display, new Date());
    }

    public static String toStorage(String display, Date asOf) {
        if (display == null || display.trim().isEmpty()) {
            return display;
        }
        try {
            String trimmed = display.trim();
            if (DISPLAY_FORMAT_PATTERN.matcher(trimmed).matches() && asOf != null) {
                return new SimpleDateFormat("yyMMdd").format(asOf) + trimmed;
            }
        } catch (Exception e) {
            LogEvent.logError("SampleNumberUtil", "toStorage", e.toString());
        }
        return display;
    }

    /**
     * Persisting classification: an explicit AUTO type, or no type with an
     * AUTO-shaped number. Everything else is MANUAL.
     */
    public static boolean isAutoType(String type, String number) {
        if (TYPE_AUTO.equalsIgnoreCase(type)) {
            return true;
        }
        if (type != null && !type.trim().isEmpty()) {
            return false;
        }
        return isDisplayFormat(number) || isStoredAutoFormat(number);
    }

    /**
     * AUTO numbers must be 4-digit display or 10-digit stored form; MANUAL numbers
     * exactly 5 digits.
     */
    public static boolean isValidForType(String type, String number) {
        if (number == null || number.trim().isEmpty()) {
            return false;
        }
        String trimmed = number.trim();
        if (isAutoType(type, trimmed)) {
            return isDisplayFormat(trimmed) || isStoredAutoFormat(trimmed);
        }
        return isManualFormat(trimmed);
    }

    public static boolean isManualFormat(String s) {
        return s != null && MANUAL_FORMAT_PATTERN.matcher(s.trim()).matches();
    }

    /**
     * True when {@code incoming} (display or stored form) is the AUTO number the
     * sample already holds. Callers must then keep the stored value: re-running
     * {@link #toStorage(String)} would re-stamp a prior-day number with today's
     * date.
     */
    public static boolean isUnchangedAutoNumber(String storedNumber, String storedType, String incoming) {
        if (!"AUTO".equalsIgnoreCase(storedType) || !isStoredAutoFormat(storedNumber) || incoming == null) {
            return false;
        }
        String trimmed = incoming.trim();
        return trimmed.equals(storedNumber.trim()) || trimmed.equals(toDisplay(storedNumber));
    }

    public static boolean isStoredAutoFormat(String s) {
        if (s == null || s.trim().isEmpty()) {
            return false;
        }
        try {
            return STORED_AUTO_PATTERN.matcher(s.trim()).matches();
        } catch (Exception e) {
            LogEvent.logError("SampleNumberUtil", "isStoredAutoFormat", e.toString());
            return false;
        }
    }

    public static boolean isDisplayFormat(String s) {
        if (s == null || s.trim().isEmpty()) {
            return false;
        }
        try {
            return DISPLAY_FORMAT_PATTERN.matcher(s.trim()).matches();
        } catch (Exception e) {
            LogEvent.logError("SampleNumberUtil", "isDisplayFormat", e.toString());
            return false;
        }
    }

    public static List<String> storageKeysForLookback(String fourDigit) {
        return storageKeysForLookback(fourDigit, LOOKBACK_CALENDAR_DAYS, new Date());
    }

    public static List<String> storageKeysForLookback(String fourDigit, int calendarDays, Date asOf) {
        try {
            if (!isDisplayFormat(fourDigit) || calendarDays < 1 || asOf == null) {
                return Collections.emptyList();
            }
            String seq = fourDigit.trim();
            Calendar cal = Calendar.getInstance();
            cal.setTime(asOf);
            SimpleDateFormat fmt = new SimpleDateFormat("yyMMdd");
            List<String> keys = new ArrayList<>(calendarDays);
            for (int i = 0; i < calendarDays; i++) {
                if (i > 0) {
                    cal.add(Calendar.DATE, -1);
                }
                keys.add(fmt.format(cal.getTime()) + seq);
            }
            return keys;
        } catch (Exception e) {
            LogEvent.logError("SampleNumberUtil", "storageKeysForLookback", e.toString());
            return Collections.emptyList();
        }
    }
}
