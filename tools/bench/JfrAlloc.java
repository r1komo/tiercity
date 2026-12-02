import jdk.jfr.consumer.*;
import java.nio.file.*;
import java.util.*;

/** JFR 할당 표본 집계(바이트 가중): 스레드 묶음별 할당 위치. java JfrAlloc.java rec.jfr [시작ms 끝ms] */
public class JfrAlloc {
    public static void main(String[] a) throws Exception {
        long t0 = a.length > 2 ? Long.parseLong(a[1]) : Long.MIN_VALUE, t1 = a.length > 2 ? Long.parseLong(a[2]) : Long.MAX_VALUE;
        Map<String, Long> byGroup = new TreeMap<>();
        Map<String, Long> site = new HashMap<>(), ours = new HashMap<>(), cls = new HashMap<>();
        long total = 0;
        try (RecordingFile rf = new RecordingFile(Path.of(a[0]))) {
            while (rf.hasMoreEvents()) {
                RecordedEvent e = rf.readEvent();
                if (!e.getEventType().getName().equals("jdk.ObjectAllocationSample")) continue;
                long ms = e.getStartTime().toEpochMilli();
                if (ms < t0 || ms > t1) continue;
                long w = e.getLong("weight");
                RecordedThread th = e.getThread("eventThread");
                String g = JfrTop.group(th == null ? null : th.getJavaName());
                if (g.startsWith("ChunkBuild")) g = "ChunkBuild";
                byGroup.merge(g, w, Long::sum);
                total += w;
                RecordedClass c = e.getClass("objectClass");
                cls.merge(g + " | " + (c == null ? "?" : c.getName()), w, Long::sum);
                RecordedStackTrace st = e.getStackTrace();
                if (st == null) continue;
                List<RecordedFrame> fr = st.getFrames();
                // 할당 위치: JDK·fastutil·DFU 바깥의 첫 프레임 2개
                StringBuilder sb = new StringBuilder();
                int got = 0;
                for (RecordedFrame f : fr) {
                    String t = f.getMethod().getType().getName();
                    if (t.startsWith("java.") || t.startsWith("jdk.") || t.startsWith("it.unimi") || t.startsWith("com.google")) continue;
                    if (got++ > 0) sb.append(" < ");
                    sb.append(JfrTop.nm(f));
                    if (got >= 3) break;
                }
                site.merge(g + " | " + sb, w, Long::sum);
                for (RecordedFrame f : fr) {
                    if (f.getMethod().getType().getName().startsWith("com.example.tiercity")) {
                        ours.merge(g + " | " + JfrTop.nm(f), w, Long::sum);
                        break;
                    }
                }
            }
        }
        System.out.printf("total %.1f GB%n", total / 1e9);
        for (Map.Entry<String, Long> en : byGroup.entrySet()) System.out.printf("  %-30s %6.1f%%%n", en.getKey(), en.getValue() * 100.0 / total);
        show("sites", site, total, 35);
        show("ours", ours, total, 25);
        show("classes", cls, total, 20);
    }

    static void show(String t, Map<String, Long> m, long total, int lim) {
        System.out.println("-- " + t);
        m.entrySet().stream().sorted((x, y) -> Long.compare(y.getValue(), x.getValue())).limit(lim)
                .forEach(en -> System.out.printf("  %5.1f%% %s%n", en.getValue() * 100.0 / total, en.getKey()));
    }
}
