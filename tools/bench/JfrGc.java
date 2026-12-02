import jdk.jfr.consumer.*;
import java.nio.file.*;
import java.util.*;

/** JFR GC 멈춤 집계: java JfrGc.java rec.jfr [시작ms 끝ms]. 구간 안 GC 종류별 횟수·멈춤 합·최대, 20ms/50ms 넘는 멈춤 수, 힙 사용량. */
public class JfrGc {
    public static void main(String[] a) throws Exception {
        long t0 = a.length > 2 ? Long.parseLong(a[1]) : Long.MIN_VALUE, t1 = a.length > 2 ? Long.parseLong(a[2]) : Long.MAX_VALUE;
        Map<String, double[]> by = new TreeMap<>();        // 횟수, 멈춤 합, 최대
        int over20 = 0, over50 = 0;
        double heapMax = 0, heapSum = 0;
        int heapN = 0;
        try (RecordingFile rf = new RecordingFile(Path.of(a[0]))) {
            while (rf.hasMoreEvents()) {
                RecordedEvent e = rf.readEvent();
                long ms = e.getStartTime().toEpochMilli();
                if (ms < t0 || ms > t1) continue;
                String n = e.getEventType().getName();
                if (n.equals("jdk.GarbageCollection")) {
                    double p = e.getDuration("sumOfPauses").toNanos() / 1e6;
                    double[] v = by.computeIfAbsent(e.getString("name") + " / " + e.getString("cause"), k -> new double[3]);
                    v[0]++;
                    v[1] += p;
                    v[2] = Math.max(v[2], p);
                    if (p > 20) over20++;
                    if (p > 50) over50++;
                } else if (n.equals("jdk.GCHeapSummary") && "After GC".equals(e.getString("when"))) {
                    double u = e.getLong("heapUsed") / 1048576.0;
                    heapMax = Math.max(heapMax, u);
                    heapSum += u;
                    heapN++;
                }
            }
        }
        double total = 0;
        for (Map.Entry<String, double[]> en : by.entrySet()) {
            double[] v = en.getValue();
            total += v[1];
            System.out.printf("  %-50s %4.0f회, 멈춤 합 %7.1fms, 최대 %6.1fms%n", en.getKey(), v[0], v[1], v[2]);
        }
        System.out.printf("멈춤 합 %.0fms, 20ms 넘음 %d, 50ms 넘음 %d, GC 뒤 힙 평균 %.0fMB 최대 %.0fMB%n", total, over20, over50, heapN == 0 ? 0 : heapSum / heapN, heapMax);
    }
}
