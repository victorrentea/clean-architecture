package victor.training.clean;

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static java.util.stream.Collectors.toCollection;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the C4 diagram adoc/packages.puml an exact picture of how the packages of this module depend on each other:
 * <ol>
 *   <li>every package has a Component box (its 3rd argument = the exact package name)</li>
 *   <li>every real dependency between two packages is drawn as a Rel arrow</li>
 *   <li>every Rel arrow drawn is a real dependency (no stale arrows)</li>
 * </ol>
 * ArchUnit's built-in adhereToPlantUmlDiagram() only understands "[box] <<package>>" syntax, not C4 macros,
 * so the diagram is parsed here. When this fails: fix the code, or update the diagram.
 */
class PackageDiagramTest {
  private static final String ROOT = "victor.training.clean";
  private static final Path DIAGRAM = Path.of("../adoc/packages.puml"); // tests run in clean-application/

  // Component(alias, "label", "package", ...)
  private static final Pattern COMPONENT = Pattern.compile("^\\s*Component\\w*\\(\\s*(\\w+)\\s*,\\s*\"[^\"]*\"\\s*,\\s*\"([^\"]+)\"");
  // Rel(from, to, ...) and its variants: Rel_D, Rel_U, BiRel...
  private static final Pattern REL = Pattern.compile("^\\s*Rel\\w*\\(\\s*(\\w+)\\s*,\\s*(\\w+)");

  private final JavaClasses classes = new ClassFileImporter()
      .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
      .importPackages(ROOT);

  @Test
  void everyPackageHasABox() throws IOException {
    Set<String> packages = classes.stream()
        .map(JavaClass::getPackageName)
        .collect(toCollection(TreeSet::new));

    assertThat(components().values())
        .describedAs("Packages without a Component in " + DIAGRAM)
        .containsAll(packages);
  }

  @Test
  void everyDependencyIsDrawnAsAnArrow() throws IOException {
    Set<String> drawn = arrows();
    classes().should(new ArchCondition<>("only depend on packages they have an arrow to in " + DIAGRAM) {
      @Override
      public void check(JavaClass clazz, ConditionEvents events) {
        for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
          String edge = edge(clazz, dependency.getTargetClass());
          if (edge != null && !drawn.contains(edge)) {
            events.add(SimpleConditionEvent.violated(dependency, "No arrow " + edge + " for: " + dependency.getDescription()));
          }
        }
      }
    }).check(classes);
  }

  @Test
  void everyArrowIsARealDependency() throws IOException {
    Set<String> real = new TreeSet<>();
    for (JavaClass clazz : classes) {
      for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
        String edge = edge(clazz, dependency.getTargetClass());
        if (edge != null) {
          real.add(edge);
        }
      }
    }

    assertThat(real)
        .describedAs("Arrows in " + DIAGRAM + " that no class depends on anymore: remove them")
        .containsAll(arrows());
  }

  /** "fromPackage -> toPackage", or null if it's not a dependency between two different packages of ours */
  private static String edge(JavaClass from, JavaClass to) {
    String fromPackage = from.getPackageName();
    String toPackage = to.getPackageName();
    boolean ours = toPackage.equals(ROOT) || toPackage.startsWith(ROOT + ".");
    return ours && !fromPackage.equals(toPackage) ? fromPackage + " -> " + toPackage : null;
  }

  /** component alias → exact package */
  private Map<String, String> components() throws IOException {
    Map<String, String> components = new TreeMap<>();
    for (String line : Files.readAllLines(DIAGRAM)) {
      Matcher m = COMPONENT.matcher(line);
      if (m.find()) {
        components.put(m.group(1), m.group(2).trim());
      }
    }
    return components;
  }

  /** arrows, as "fromPackage -> toPackage" */
  private Set<String> arrows() throws IOException {
    Map<String, String> components = components();
    Set<String> arrows = new TreeSet<>();
    for (String line : Files.readAllLines(DIAGRAM)) {
      Matcher m = REL.matcher(line);
      if (m.find()) {
        arrows.add(packageOf(components, m.group(1)) + " -> " + packageOf(components, m.group(2)));
      }
    }
    return arrows;
  }

  private static String packageOf(Map<String, String> components, String alias) {
    String pkg = components.get(alias);
    if (pkg == null) {
      throw new IllegalStateException("Rel to/from an undeclared Component: " + alias);
    }
    return pkg;
  }
}
