package victor.training.clean;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.library.dependencies.Slice;
import com.tngtech.archunit.library.dependencies.Slices;

import java.util.*;

import static java.util.stream.Collectors.toCollection;
import static java.util.stream.Collectors.toMap;

/**
 * The packages of clean-application and the dependencies between them, as the compiled code really is,
 * plus the comparison with what a diagram draws. Shared by the diagram tests.
 * <p>Package names are relative to {@value #BASE}; that package itself is called {@value #ROOT}.
 * A dependency between a package and its own sub-packages is not an arrow: the box around them shows it.
 */
class PackageGraph {
  static final String BASE = "victor.training.clean";
  static final String ROOT = "clean";

  record Arrow(String from, String to, boolean red) {
    String key() {
      return from + " -> " + to;
    }

    @Override
    public String toString() {
      return from + (red ? " ==red==> " : " --> ") + to;
    }
  }

  private final JavaClasses classes = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_JARS)
      .importPackages(BASE);

  /** One ArchUnit slice per package: "clean", "clean.application.dto"... */
  private final Slices slices = Slices.matching("victor.training.(**)").transform(classes);

  final Set<String> packages = slices.stream().map(PackageGraph::shortName).collect(toCollection(TreeSet::new));
  /** red = part of a dependency cycle */
  final Set<Arrow> arrows = arrows();

  private Set<Arrow> arrows() {
    Map<String, Set<String>> graph = new TreeMap<>();
    for (Slice slice : slices) {
      for (Dependency dependency : slice.getDependenciesFromSelf()) {
        String to = shortName(dependency.getTargetClass().getBaseComponentType().getPackageName());
        if (packages.contains(to)) { // not the JDK or a library
          graph.computeIfAbsent(shortName(slice), k -> new TreeSet<>()).add(to);
        }
      }
    }
    Set<Arrow> arrows = new LinkedHashSet<>();
    graph.forEach((from, targets) -> targets.stream()
        .filter(to -> !nested(from, to)) // shown by the box, not by an arrow
        .forEach(to -> arrows.add(new Arrow(from, to, reachable(graph, to, from))))); // to ~> from closes a cycle
    return arrows;
  }

  /** @return every way the drawn diagram differs from the code; empty = in sync */
  List<String> differencesFrom(Set<String> drawnPackages, Set<Arrow> drawnArrows) {
    List<String> problems = new ArrayList<>();
    difference(packages, drawnPackages).forEach(p -> problems.add("Package missing from diagram: [" + p + "]"));
    difference(drawnPackages, packages).stream()
        .filter(p -> packages.stream().noneMatch(actual -> nested(p, actual))) // a box that only groups sub-packages
        .forEach(p -> problems.add("Package in diagram but not in code: [" + p + "]"));

    Map<String, Arrow> actualByKey = arrows.stream().collect(toMap(Arrow::key, a -> a));
    Map<String, Arrow> drawnByKey = drawnArrows.stream().collect(toMap(Arrow::key, a -> a, (a, b) -> a));
    difference(actualByKey.keySet(), drawnByKey.keySet()).forEach(k -> problems.add("Arrow missing from diagram: " + actualByKey.get(k)));
    difference(drawnByKey.keySet(), actualByKey.keySet()).forEach(k -> problems.add("Arrow in diagram but no such dependency: " + drawnByKey.get(k)));
    actualByKey.forEach((key, actual) -> {
      Arrow drawn = drawnByKey.get(key);
      if (drawn != null && drawn.red() != actual.red()) {
        problems.add("Arrow should be " + (actual.red() ? "RED (part of a cycle)" : "black (no cycle)") + ": " + actual);
      }
    });
    return problems;
  }

  /** One package is inside the other: application and application.dto */
  private static boolean nested(String a, String b) {
    return a.startsWith(b + ".") || b.startsWith(a + ".");
  }

  private static boolean reachable(Map<String, Set<String>> graph, String start, String goal) {
    Deque<String> toVisit = new ArrayDeque<>(List.of(start));
    Set<String> seen = new HashSet<>();
    while (!toVisit.isEmpty()) {
      String current = toVisit.pop();
      if (current.equals(goal)) return true;
      if (seen.add(current)) toVisit.addAll(graph.getOrDefault(current, Set.of()));
    }
    return false;
  }

  private static String shortName(Slice slice) {
    return shortName("victor.training." + slice.getNamePart(1));
  }

  private static String shortName(String packageName) {
    return packageName.equals(BASE) ? ROOT : packageName.replaceFirst("^" + BASE.replace(".", "\\.") + "\\.", "");
  }

  private static <T> Set<T> difference(Set<T> a, Set<T> b) {
    Set<T> result = new TreeSet<>(a);
    result.removeAll(b);
    return result;
  }
}
