package app.stayawake;

/**
 * Validation and wording for requests from Aster. Plain Java with no Android types,
 * so it is covered by JVM unit tests.
 *
 * Interface (kept compatible with Aster's Controls.java):
 *   String extra "command": on | off | toggle | status
 *   Integer extra "minutes": optional, only with "on", 1..1440
 */
final class AsterRequest {
    enum Kind { ON, OFF, TOGGLE, STATUS }

    static final int MIN_MINUTES = 1;
    static final int MAX_MINUTES = 1440;

    final Kind kind;
    /** Requested duration, or null to use Stay Awake's configured duration. */
    final Integer minutes;

    private AsterRequest(Kind kind, Integer minutes) {
        this.kind = kind;
        this.minutes = minutes;
    }

    /**
     * @param command    the "command" extra (null if missing)
     * @param hasMinutes whether a "minutes" extra is present at all
     * @param rawMinutes its raw value, any type
     * @return the request, or null if it must be rejected without changing anything
     */
    static AsterRequest parse(String command, boolean hasMinutes, Object rawMinutes) {
        if (command == null) return null;
        Kind kind;
        switch (command) {
            case "on": kind = Kind.ON; break;
            case "off": kind = Kind.OFF; break;
            case "toggle": kind = Kind.TOGGLE; break;
            case "status": kind = Kind.STATUS; break;
            default: return null;
        }
        if (!hasMinutes) return new AsterRequest(kind, null);
        if (kind != Kind.ON) return null;                  // a duration only makes sense with "on"
        if (!(rawMinutes instanceof Integer)) return null; // wrong type, e.g. "30" as a string
        int m = (Integer) rawMinutes;
        if (m < MIN_MINUTES || m > MAX_MINUTES) return null;
        return new AsterRequest(kind, m);
    }

    /** "toggle" decided from the real service state; other kinds unchanged. */
    Kind resolve(boolean actuallyOn) {
        if (kind != Kind.TOGGLE) return kind;
        return actuallyOn ? Kind.OFF : Kind.ON;
    }

    /** 30 → "30 min", 120 → "2 h", 90 → "1 h 30 min". */
    static String duration(int minutes) {
        if (minutes < 60) return minutes + " min";
        int h = minutes / 60, m = minutes % 60;
        return m == 0 ? h + " h" : h + " h " + m + " min";
    }

    /** Message after a confirmed start. 0 minutes = until turned off. */
    static String onMessage(int minutes) {
        return minutes <= 0 ? "On until turned off" : "On for " + duration(minutes);
    }

    /** Message for "status". endAt 0 = no end time. */
    static String statusMessage(boolean on, long endAt, long now) {
        if (!on) return "Off";
        if (endAt == 0) return "On until turned off";
        int left = (int) Math.max(1, (endAt - now + 59_999) / 60_000);
        return "On · " + duration(left) + " left";
    }
}
