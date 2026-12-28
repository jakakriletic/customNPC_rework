package noppes.npcs.rework.soul;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import noppes.npcs.LogWriter;

/** M35: everything that was said with one who has a soul, and what he did, for good: a line of text for each, beside his papers. */
final class Chronicle {
    /** Somebody to him; he himself; what happened; what he set about; one of his men. */
    static final byte SAID = 0, SELF = 1, EVENT = 2, DEED = 3, MAN = 4;
    static final class Line {
        final long at; final byte kind; final String who, to, text;
        Line(long at, byte kind, String who, String to, String text) { this.at = at; this.kind = kind; this.who = who; this.to = to; this.text = text; }
        /** A stranger sees of it only his own talk with him. */
        boolean open(String player) { return kind == SAID ? who.equals(player) : kind == SELF && to.equals(player); }
        String row() { return at + "\t" + kind + "\t" + who + "\t" + to + "\t" + text; }
    }
    static final int KEPT = 4000;

    private final File file;
    final List<Line> lines = new ArrayList<Line>();
    private final StringBuilder fresh = new StringBuilder();
    private int rows;

    Chronicle(File f) {
        file = f;
        if (!f.exists()) { return; }
        try {
            List<String> l = Files.readAllLines(f.toPath(), StandardCharsets.UTF_8);
            rows = l.size();
            for (String s : l.subList(Math.max(0, l.size() - KEPT), l.size())) { Line x = parse(s); if (x != null) { lines.add(x); } }
        } catch (IOException bad) { LogWriter.error("RWSOUL talk " + f.getName(), bad); }
    }
    static Line parse(String s) {
        String[] v = s.split("\t", 5);
        if (v.length < 5) { return null; }
        try { return new Line(Long.parseLong(v[0]), Byte.parseByte(v[1]), v[2], v[3], v[4]); } catch (NumberFormatException odd) { return null; }
    }
    private static String clean(String s) { return s.replaceAll("[\\p{Cntrl}\u00a7]+", " ").trim(); }

    Line add(byte kind, String who, String to, String text) {
        Line l = new Line(System.currentTimeMillis(), kind, clean(who), clean(to), clean(text));
        lines.add(l);
        if (lines.size() > KEPT + 200) { lines.subList(0, 200).clear(); }
        fresh.append(l.row()).append('\n');
        return l;
    }
    void save() {
        if (fresh.length() == 0) { return; }
        try {
            // Now and then the oldest go, so that the file does not grow without end.
            if (rows > KEPT * 2) {
                StringBuilder b = new StringBuilder();
                for (Line l : lines) { b.append(l.row()).append('\n'); }
                File n = new File(file.getPath() + ".new");
                Files.write(n.toPath(), b.toString().getBytes(StandardCharsets.UTF_8));
                Files.move(n.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                rows = lines.size();
            } else {
                for (int i = 0; i < fresh.length(); i++) { if (fresh.charAt(i) == '\n') { rows++; } }
                Files.write(file.toPath(), fresh.toString().getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            }
            fresh.setLength(0);
        } catch (IOException bad) { LogWriter.error("RWSOUL talk " + file.getName(), bad); }
    }
}
