package io.freemytv;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

public final class OriginalRecordTest {
    private static final Set<String> NONE = Collections.emptySet();
    private static int assertions;

    private static Set<String> set(String... pkgs) { return new HashSet<>(Arrays.asList(pkgs)); }
    private static void same(Object got, Object expected, String what) {
        assertions++;
        if (got == null ? expected != null : !got.equals(expected)) {
            throw new AssertionError(what + ": expected " + expected + ", got " + got);
        }
    }

    public static void main(String[] args) {
        // The list, as `settings get global` answers.
        same(OriginalRecord.packages("com.a.one,com.b.two\n"), set("com.a.one", "com.b.two"), "a list");
        same(OriginalRecord.packages("null\n"), NONE, "never written");
        same(OriginalRecord.packages(""), NONE, "empty");
        same(OriginalRecord.packages(null), NONE, "no value (the app's own read)");
        same(OriginalRecord.packages("com.a.one;reboot,$(id),com.b.two"), set("com.b.two"), "only package names reach the shell");

        // What was there before the switch: home screen, screensaver app, screensaver setting, JmLauncher's property.
        String text = OriginalRecord.write("com.vendor.home/.Main$Tv", "com.vendor.dream/.Dream", "com.vendor.dream/.Dream,com.b/.D", "com.htc.home");
        OriginalRecord back = OriginalRecord.read(text + "\n");
        same(back.home, "com.vendor.home/.Main$Tv", "the home screen, a nested class too");
        same(back.dream, "com.vendor.dream/.Dream", "the screensaver app");
        same(back.saver, "com.vendor.dream/.Dream,com.b/.D", "the screensaver setting");
        same(back.jm, "com.htc.home", "JmLauncher's property");
        same(OriginalRecord.read(OriginalRecord.write("", "", "", "")).home, "", "written, with nothing known");
        same(OriginalRecord.read("null"), null, "never written: nothing to adopt");
        same(OriginalRecord.read(null), null, "no value");
        same(OriginalRecord.read("com.vendor.home/.Main"), null, "not ours");
        OriginalRecord bad = OriginalRecord.read("a.b/.C';reboot;'x/.Y;a.b/.C,$(id)/.D;a b");
        same(bad, null, "too many parts");
        bad = OriginalRecord.read("a.b/.C' x;$(id)/.D;a.b/.C,x y/.D;a b");
        same(bad.home + bad.dream + bad.saver + bad.jm, "", "nothing unexpected reaches the shell");
        same(OriginalRecord.write("a.b/.C' x", "a.b/.D", "null", "a b"), ";a.b/.D;;", "nor the TV's settings");

        // Whether Original has something to do after an uninstall, Clear data or an Original that partly worked.
        same(OriginalRecord.pending(null, null), false, "a TV never switched");
        same(OriginalRecord.pending("null", ""), false, "a TV never switched, as the shell says it");
        same(OriginalRecord.pending("com.a.one", null), true, "a list from an older version");
        same(OriginalRecord.pending(null, text), true, "the home screen didn't come back");

        // What Original turns on.
        Set<String> off = set("com.vendor.home", "com.a.promo", "com.their.off");
        Set<String> record = set("com.vendor.home", "com.a.promo", "com.back.already");
        same(OriginalRecord.toEnable(NONE, record, off, NONE, NONE), set("com.vendor.home", "com.a.promo"),
                "after a reinstall: the recorded ones that are off, never one the person turned off");
        same(OriginalRecord.toEnable(NONE, NONE, off, NONE, NONE), NONE, "no record: nothing");
        same(OriginalRecord.toEnable(set("com.a.promo"), record, off, set("com.kept.off"), set("com.kept.off", "com.vendor.home")),
                set("com.vendor.home", "com.a.promo"), "from Free My TV mode: minus what was off before it");
        same(OriginalRecord.toEnable(NONE, record, off, set("com.a.promo"), NONE), set("com.vendor.home", "com.a.promo"),
                "recorded as ours wins over kept off");

        // What is off now, as `pm list packages -d && echo checked` answers.
        same(OriginalRecord.offNow("package:com.a.one\npackage:com.b.two\nchecked\n"), set("com.a.one", "com.b.two"), "a finished list");
        same(OriginalRecord.offNow("checked\n"), NONE, "nothing is off");
        same(OriginalRecord.offNow(""), null, "no answer isn't \"nothing is off\"");
        same(OriginalRecord.offNow("Error: Could not access the Package Manager\n"), null, "an error");
        same(OriginalRecord.offNow("package:com.a.one\n"), null, "a list cut short");
        same(OriginalRecord.offNow("package:checked\n"), null, "a package of that name");

        // What stays in the TV's record.
        same(OriginalRecord.keep(NONE, record, off), set("com.vendor.home", "com.a.promo"), "still off because of us: never lost");
        same(OriginalRecord.keep(set("com.new.off", "com.is.on"), NONE, set("com.new.off")), set("com.new.off"), "one that's on is dropped");
        same(OriginalRecord.keep(NONE, record, NONE), NONE, "all back: cleared");
        same(OriginalRecord.keep(set("com.new.off"), record, null), set("com.new.off", "com.vendor.home", "com.a.promo", "com.back.already"),
                "the TV didn't say what is off: everything stays");

        // The stock home screen, found among the recorded packages once they are back on.
        String vendor = "com.vendor.home/.Main", google = "com.google.android.apps.tv.launcherx/.home.HomeActivity";
        String setup = "com.google.android.tungsten.setupwraith/.RecoveryActivity", theirs = "com.their.launcher/.Home";
        String fallback = "com.android.tv.settings/.system.FallbackHome";
        Set<String> all = set("com.vendor.home", "com.google.android.apps.tv.launcherx", "com.google.android.tungsten.setupwraith", "com.a.promo");
        String google1 = "com.google.android.apps.tv.launcherx";
        Set<String> notHomes = set("com.google.android.tungsten.setupwraith", "com.b.promo");
        same(OriginalRecord.homeAmong("2 activities found:\n  " + vendor + "\n  " + theirs + "\n  " + fallback, all, google1, notHomes), vendor,
                "the recorded one, not another launcher");
        same(OriginalRecord.homeAmong(google + "\n" + setup, all, google1, notHomes), google, "Google TV's, never its setup app");
        same(OriginalRecord.homeAmong(google + "\n" + vendor, all, google1, notHomes), vendor, "the other one, where Google TV's went off beside it");
        same(OriginalRecord.homeAmong(theirs + "\n" + fallback, all, google1, notHomes), "", "none of ours");
        same(OriginalRecord.homeAmong(vendor + "\ncom.a.promo/.Home", all, google1, notHomes), "", "two: don't guess");
        same(OriginalRecord.homeAmong(vendor + "\n" + vendor, all, google1, notHomes), vendor, "the same one twice");
        String promo = "com.b.promo/.Home";
        all.add("com.b.promo");
        same(OriginalRecord.homeAmong(promo + "\n" + google, all, google1, notHomes), google, "Google TV's, not a promo app that opens HOME too");
        same(OriginalRecord.homeAmong(promo + "\n" + vendor, all, google1, notHomes), vendor, "nor beside another TV's");
        same(OriginalRecord.homeAmong(promo, all, google1, notHomes), "", "nor alone");

        System.out.println("OriginalRecord: " + assertions + " checks passed.");
    }
}
