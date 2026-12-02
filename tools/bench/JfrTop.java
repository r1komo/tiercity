import jdk.jfr.consumer.*;
import java.nio.file.*;
import java.util.*;

/** JFR 실행 표본 집계. java JfrTop.java rec.jfr [시작ms 끝ms] [스레드그룹] */
public class JfrTop {
    static String group(String n) {
        if (n == null) return "?";
        if (n.startsWith("Render thread")) return "Render";
        if (n.startsWith("Server thread")) return "Server";
        if (n.startsWith("Worker-Main")) return "Worker";
        if (n.startsWith("Chunk") || n.contains("Section")) return "ChunkBuild:" + n;
        if (n.startsWith("IO-Worker")) return "IO";
        return n.replaceAll("[-#]?\\d+$", "");
    }

    static String nm(RecordedFrame f) {
        RecordedMethod m = f.getMethod();
        String t = m.getType().getName();
        return t.substring(t.lastIndexOf('.') + 1) + "." + m.getName();
    }

    public static void main(String[] a) throws Exception {
        long t0 = a.length > 2 ? Long.parseLong(a[1]) : Long.MIN_VALUE, t1 = a.length > 2 ? Long.parseLong(a[2]) : Long.MAX_VALUE;
        String only = a.length > 3 ? a[3] : null;
        Map<String, Integer> n = new TreeMap<>();
        Map<String, Map<String, Integer>> self = new HashMap<>(), tot = new HashMap<>(), ours = new HashMap<>();
        try (RecordingFile rf = new RecordingFile(Path.of(a[0]))) {
            while (rf.hasMoreEvents()) {
                RecordedEvent e = rf.readEvent();
                String type = e.getEventType().getName();
                boolean nat = type.equals("jdk.NativeMethodSample");
                if (!nat && !type.equals("jdk.ExecutionSample")) continue;
                long ms = e.getStartTime().toEpochMilli();
                if (ms < t0 || ms > t1) continue;
                RecordedThread th = e.getThread("sampledThread");
                String g = group(th == null ? null : th.getJavaName());
                if (g.startsWith("ChunkBuild")) g = "ChunkBuild";
                if (only != null && !g.equals(only)) continue;
                g = g + (nat ? " [native]" : "");
                RecordedStackTrace st = e.getStackTrace();
                if (st == null) continue;
                List<RecordedFrame> fr = st.getFrames();
                n.merge(g, 1, Integer::sum);
                if (!fr.isEmpty()) self.computeIfAbsent(g, k -> new HashMap<>()).merge(nm(fr.get(0)), 1, Integer::sum);
                Set<String> seen = new HashSet<>();
                String firstOurs = null;
                for (RecordedFrame f : fr) {
                    String s = nm(f);
                    if (firstOurs == null && f.getMethod().getType().getName().startsWith("com.example.tiercity")) firstOurs = s;
                    if (seen.add(s)) tot.computeIfAbsent(g, k -> new HashMap<>()).merge(s, 1, Integer::sum);
                }
                if (firstOurs != null) ours.computeIfAbsent(g, k -> new HashMap<>()).merge(firstOurs, 1, Integer::sum);
            }
        }
        List<Map.Entry<String, Integer>> gs = new ArrayList<>(n.entrySet());
        gs.sort((x, y) -> y.getValue() - x.getValue());
        for (Map.Entry<String, Integer> ge : gs) {
            String g = ge.getKey();
            int c = ge.getValue();
            if (c < 50) continue;
            System.out.printf("== %s: %d%n", g, c);
            print("self", self.get(g), c, 15);
            print("total", tot.get(g), c, 140);
            print("ours(innermost)", ours.get(g), c, 15);
        }
    }

    static void print(String title, Map<String, Integer> m, int c, int lim) {
        if (m == null) return;
        System.out.println("  -- " + title);
        m.entrySet().stream().sorted((x, y) -> y.getValue() - x.getValue()).limit(lim)
                .forEach(en -> System.out.printf("   %5.1f%% %s%n", en.getValue() * 100.0 / c, en.getKey()));
    }
}
