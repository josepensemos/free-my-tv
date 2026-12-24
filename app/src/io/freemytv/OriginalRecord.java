package io.freemytv;

import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * What the switch keeps in the TV's own settings, since an uninstall or Clear data erases our state file: the packages
 * it turned off (#142), and what was there before it (this class's fields), so Original still brings everything back.
 * No Android classes, so the rules run in a plain JVM test (tests/OriginalRecordTest.java). Another app with the
 * permission could write there too: only package and component names come out of it.
 */
final class OriginalRecord {
    // Nested classes ("Outer$Inner") are valid; every shell command that takes one quotes it, so $ stays literal.
    static final Pattern COMPONENT = Pattern.compile("[A-Za-z][\\w.]*/[\\w.$]+");

    /** The home screen, the default screensaver, the screensaver setting and JmLauncher's property; "" when unknown. */
    final String home, dream, saver, jm;

    private OriginalRecord(String home, String dream, String saver, String jm) {
        this.home = safeComponent(home);
        this.dream = safeComponent(dream);
        this.saver = safeComponents(saver);
        this.jm = jm.matches("[\\w.]*") ? jm : "";
    }

    static String write(String home, String dream, String saver, String jm) {
        OriginalRecord r = new OriginalRecord(home, dream, saver, jm);
        return r.home + ";" + r.dream + ";" + r.saver + ";" + r.jm;
    }

    /** null when nothing was written. */
    static OriginalRecord read(String value) {
        String[] parts = value == null ? new String[0] : value.trim().split(";", -1);
        return parts.length == 4 ? new OriginalRecord(parts[0], parts[1], parts[2], parts[3]) : null;
    }

    /** The recorded packages, from the setting's value ("null" or null when it was never written). */
    static Set<String> packages(String value) {
        Set<String> out = new HashSet<>();
        String v = value == null ? "" : value.trim();
        if (!v.equals("null")) for (String pkg : v.split(",")) if (pkg.matches("[\\w.]+")) out.add(pkg);
        return out;
    }

    /** Whether a switch's work is still on the TV, by the two settings' values. */
    static boolean pending(String packages, String original) {
        return !packages(packages).isEmpty() || read(original) != null;
    }

    /**
     * What Original turns on: what the state file says went off ({@code disabled}), the recorded packages that are off
     * now, and {@code more} (the TV's own ones, only in Free My TV mode), minus what was off before the switch.
     */
    static Set<String> toEnable(Set<String> disabled, Set<String> recorded, Set<String> offNow, Set<String> keptOff, Set<String> more) {
        Set<String> out = new HashSet<>(disabled);
        out.addAll(more);
        out.removeAll(keptOff);
        for (String pkg : recorded) if (offNow.contains(pkg)) out.add(pkg);
        return out;
    }

    /**
     * The packages in {@code pm list packages -d && echo checked}; null when it didn't finish: an empty answer must not
     * read as "nothing is off", which would clear the list.
     */
    static Set<String> offNow(String answer) {
        Set<String> out = new HashSet<>();
        boolean checked = false;
        for (String line : answer.split("\n")) {
            line = line.trim();
            if (line.startsWith("package:")) out.add(line.substring(8));
            else if (line.equals("checked")) checked = true;
        }
        return checked ? out : null;
    }

    /** The list to write: ours and the recorded ones, minus those back on. All of them when offNow is null (unknown). */
    static Set<String> keep(Set<String> ours, Set<String> recorded, Set<String> offNow) {
        Set<String> out = new HashSet<>(ours);
        out.addAll(recorded);
        if (offNow != null) out.retainAll(offNow);
        return out;
    }

    /**
     * The TV's home screen when only the list was recorded (by a version before this record): of the activities that
     * open HOME, the one whose package we had turned off. Google TV's only when it's alone, since it goes off beside
     * another launcher too; never one of {@code notHomes} (its setup app, and the promo apps that open HOME too). ""
     * when there isn't exactly one.
     */
    static String homeAmong(String activities, Set<String> recorded, String googleHome, Set<String> notHomes) {
        String google = "";
        Set<String> found = new HashSet<>();
        for (String line : activities.split("\n")) {
            line = line.trim();
            if (!COMPONENT.matcher(line).matches()) continue;
            String pkg = line.substring(0, line.indexOf('/'));
            if (notHomes.contains(pkg) || !recorded.contains(pkg)) continue;
            if (pkg.equals(googleHome)) google = line; else found.add(line);
        }
        return found.isEmpty() ? google : found.size() == 1 ? found.iterator().next() : "";
    }

    static String safeComponent(String component) {
        return COMPONENT.matcher(component).matches() ? component : "";
    }

    static String safeComponents(String components) {
        for (String one : components.split(",")) {
            if (safeComponent(one).isEmpty()) return "";
        }
        return components;
    }
}
