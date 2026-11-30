package ips103.app.presentation.swing.dashboard;

import java.awt.Color;
import java.util.function.DoubleFunction;

import ips103.app.presentation.utils.i18n.Messages;

/**
 * How a figure changed against the same figure in the period before, written and
 * in the tone of what it means.
 *
 * @param change the change, such as "+10%".
 * @param tone   SUCCESS when it went the good way, WARNING when it went the other.
 */
record Trend(String change, Trend.Tone tone) {
    private static final int PERCENT = 100;

    /** What a change means, which gives the colours of its chip. */
    enum Tone {
        /** Nothing changed. */
        NEUTRAL(new Color(0xE9E8E4), new Color(0x5C5B57)),
        /** It went the good way. */
        SUCCESS(new Color(0xDCEFDC), new Color(0x2E6B2E)),
        /** It went the other way. */
        WARNING(new Color(0xF8E6CC), new Color(0x8A5A12));

        private final Color tint;
        private final Color ink;

        Tone(Color tint, Color ink) {
            this.tint = tint;
            this.ink = ink;
        }

        /** @return the background of the chip. */
        Color tint() {
            return tint;
        }

        /** @return the colour of its text. */
        Color ink() {
            return ink;
        }
    }

    /** Which way a figure is better. */
    enum Better {
        /** The more, the better, as revenue. */
        MORE,
        /** The fewer, the better, as tickets waiting. */
        LESS
    }

    /**
     * The change of a count or an amount, as a share of what it was, or the
     * difference itself when it was nothing.
     *
     * @param now    the figure of the period.
     * @param before the figure of the period before.
     * @param better which way is better.
     * @param write  writes an amount of the figure, such as money.
     * @return the change.
     */
    static Trend of(double now, double before, Better better, DoubleFunction<String> write) {
        assert better != null && write != null : "the direction and the writer are needed";
        if (before == 0)
            return now == 0 ? same() : moved("+" + write.apply(now), 1, better);
        long percent = Math.round((now - before) * PERCENT / before);
        return percent == 0 ? same()
                : moved(signed(percent) + DashboardTexts.percent((double) Math.abs(percent) / PERCENT), percent,
                        better);
    }

    /**
     * The change of a share, in percentage points: more is better.
     *
     * @param now    the share of the period, from 0 to 1.
     * @param before the share of the period before, from 0 to 1.
     * @return the change.
     */
    static Trend ofShare(double now, double before) {
        long points = Math.round((now - before) * PERCENT);
        return points == 0 ? same()
                : moved(Messages.format("dashboard.change.points", signed(points) + Math.abs(points)), points,
                        Better.MORE);
    }

    private static Trend same() {
        return new Trend(Messages.text("dashboard.change.same"), Tone.NEUTRAL);
    }

    private static Trend moved(String text, long sign, Better better) {
        boolean good = (sign > 0) == (better == Better.MORE);
        return new Trend(text, good ? Tone.SUCCESS : Tone.WARNING);
    }

    private static String signed(long sign) {
        return sign > 0 ? "+" : "-";
    }
}
