import java.nio.file.*; import java.util.*;
public class MathCheck {
  static double d(String h) { return Double.longBitsToDouble(Long.parseUnsignedLong(h, 16)); }
  static double v8hypot(double[] a) {
    double max = 0; for (double v : a) { double x = Math.abs(v); if (x > max) max = x; }
    if (max == 0) return 0;
    double sum = 0, comp = 0;
    for (double v : a) { double n = Math.abs(v) / max; double s = n * n - comp; double p = sum + s; comp = (p - sum) - s; sum = p; }
    return Math.sqrt(sum) * max;
  }
  public static void main(String[] x) throws Exception {
    Map<String,int[]> strict = new TreeMap<>(), fast = new TreeMap<>(), alt = new TreeMap<>();
    for (String line : Files.readAllLines(Path.of("mathlog.txt"))) {
      String[] t = line.split(" "); String f = t[0]; int n = Integer.parseInt(t[1]);
      double[] a = new double[n]; for (int i = 0; i < n; i++) a[i] = d(t[2+i]); double r = d(t[2+n]);
      double s, m, o = Double.NaN;
      switch (f) {
        case "pow": s = StrictMath.pow(a[0],a[1]); m = Math.pow(a[0],a[1]); break;
        case "sin": s = StrictMath.sin(a[0]); m = Math.sin(a[0]); break;
        case "cos": s = StrictMath.cos(a[0]); m = Math.cos(a[0]); break;
        case "exp": s = StrictMath.exp(a[0]); m = Math.exp(a[0]); break;
        case "tan": s = StrictMath.tan(a[0]); m = Math.tan(a[0]); break;
        case "atan2": s = StrictMath.atan2(a[0],a[1]); m = Math.atan2(a[0],a[1]); break;
        case "sqrt": s = StrictMath.sqrt(a[0]); m = Math.sqrt(a[0]); break;
        case "hypot": s = v8hypot(a); double q=0; for(double v:a) q+=v*v; m = Math.sqrt(q); o = n==2 ? StrictMath.hypot(a[0],a[1]) : Double.NaN; break;
        default: continue;
      }
      int[] cs = strict.computeIfAbsent(f, k -> new int[2]); cs[0]++; if (Double.doubleToLongBits(s) != Double.doubleToLongBits(r)) cs[1]++;
      int[] cf = fast.computeIfAbsent(f, k -> new int[2]); cf[0]++; if (Double.doubleToLongBits(m) != Double.doubleToLongBits(r)) cf[1]++;
      if (!Double.isNaN(o)) { int[] ca = alt.computeIfAbsent(f+"2", k -> new int[2]); ca[0]++; if (Double.doubleToLongBits(o) != Double.doubleToLongBits(r)) ca[1]++; }
    }
    strict.forEach((k,v) -> System.out.println("StrictMath/V8hypot " + k + ": " + v[1] + " of " + v[0] + " differ"));
    fast.forEach((k,v) -> System.out.println("Math/naive-sqrt    " + k + ": " + v[1] + " of " + v[0] + " differ"));
    alt.forEach((k,v) -> System.out.println("StrictMath.hypot   " + k + ": " + v[1] + " of " + v[0] + " differ"));
  }
}
