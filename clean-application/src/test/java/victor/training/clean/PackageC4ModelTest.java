package victor.training.clean;

import com.structurizr.Workspace;
import com.structurizr.dsl.StructurizrDslParser;
import com.structurizr.export.Diagram;
import com.structurizr.export.plantuml.C4PlantUMLExporter;
import com.structurizr.model.Component;
import com.structurizr.model.Relationship;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import net.sourceforge.plantuml.FileFormat;
import net.sourceforge.plantuml.FileFormatOption;
import net.sourceforge.plantuml.SourceStringReader;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;

import static java.util.stream.Collectors.toCollection;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Keeps the C4 model adoc/packages.dsl (Structurizr DSL) an exact picture of how the packages of this module
 * depend on each other:
 * <ol>
 *   <li>every package has a component (its technology field = the exact package name), and vice-versa</li>
 *   <li>every real dependency between two packages is a relationship in the model</li>
 *   <li>every relationship in the model is a real dependency (no stale arrows)</li>
 * </ol>
 * Then it renders every view of the model into adoc/packages-&lt;view key&gt;.svg.
 * When this fails: fix the code, or update the model.
 */
class PackageC4ModelTest {
  private static final String ROOT = "victor.training.clean";
  private static final Path ADOC = Path.of("../adoc"); // tests run in clean-application/
  private static final Path DSL = ADOC.resolve("packages.dsl");

  private static Workspace workspace;
  private static JavaClasses classes;

  @BeforeAll
  static void load() throws Exception {
    StructurizrDslParser parser = new StructurizrDslParser();
    parser.parse(new File(DSL.toString()));
    workspace = parser.getWorkspace();

    classes = new ClassFileImporter()
        .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
        .importPackages(ROOT);
  }

  @Test
  void everyPackageIsAComponent() {
    Set<String> packages = classes.stream()
        .map(JavaClass::getPackageName)
        .collect(toCollection(TreeSet::new));

    assertThat(components())
        .describedAs("Components in " + DSL + " (technology = package) vs packages in code")
        .containsExactlyInAnyOrderElementsOf(packages);
  }

  @Test
  void everyRelationshipIsARealDependency_andViceVersa() {
    Set<String> real = new TreeSet<>();
    for (JavaClass clazz : classes) {
      for (Dependency dependency : clazz.getDirectDependenciesFromSelf()) {
        String from = clazz.getPackageName();
        String to = dependency.getTargetClass().getPackageName();
        boolean ours = to.equals(ROOT) || to.startsWith(ROOT + ".");
        if (ours && !from.equals(to)) {
          real.add(from + " -> " + to);
        }
      }
    }

    assertThat(relationships())
        .describedAs("Relationships in " + DSL + " vs dependencies between packages in code")
        .containsExactlyInAnyOrderElementsOf(real);
  }

  @Test
  void renderEveryViewToSvg() throws Exception {
    for (Diagram diagram : new C4PlantUMLExporter().export(workspace)) {
      Path svg = ADOC.resolve("packages-" + diagram.getKey() + ".svg");
      // "c4plantuml.legend" "false" still emits SHOW_LEGEND(false), which C4-PlantUML reads as "show it, without stereotypes"
      String plantUml = diagram.getDefinition().replace("SHOW_LEGEND(false)", "");
      try (OutputStream out = Files.newOutputStream(svg)) {
        new SourceStringReader(plantUml).outputImage(out, new FileFormatOption(FileFormat.SVG));
      }
      assertThat(Files.readString(svg)).describedAs("PlantUML error in " + svg).doesNotContain("An error has occured");
    }
  }

  /** the package of each component */
  private static Set<String> components() {
    return workspace.getModel().getElements().stream()
        .filter(Component.class::isInstance)
        .map(e -> ((Component) e).getTechnology())
        .collect(toCollection(TreeSet::new));
  }

  /** "fromPackage -> toPackage" */
  private static Set<String> relationships() {
    Set<String> arrows = new TreeSet<>();
    for (Relationship relationship : workspace.getModel().getRelationships()) {
      if (relationship.getSource() instanceof Component from && relationship.getDestination() instanceof Component to) {
        arrows.add(from.getTechnology() + " -> " + to.getTechnology());
      }
    }
    return arrows;
  }
}
