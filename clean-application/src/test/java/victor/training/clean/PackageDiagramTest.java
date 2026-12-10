package victor.training.clean;

import org.junit.jupiter.api.Test;
import victor.training.clean.PackageGraph.Arrow;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.util.stream.Collectors.*;
import static org.assertj.core.api.Assertions.fail;

/**
 * Proves that the Mermaid package diagram is in perfect sync with the code:
 * <ul>
 *   <li>every package holding classes appears in the diagram, and no other</li>
 *   <li>every arrow a --> b in the diagram is a real dependency, and every real dependency is an arrow</li>
 *   <li>a package with sub-packages is the box around them; dependencies between it and its own sub-packages are not drawn</li>
 *   <li>an arrow is red (linkStyle ... stroke:red) exactly when it is part of a dependency cycle</li>
 * </ul>
 * On failure, the diagram as the code really is gets written to {@value #GENERATED}: diff it or copy it over.
 */
class PackageDiagramTest {
  private static final Path DIAGRAM = Path.of("src/main/java/victor/training/clean/package-dependencies.mmd");
  private static final String GENERATED = "target/package-dependencies.mmd";

  private final PackageGraph code = new PackageGraph();

  @Test
  void diagram_is_in_sync_with_the_code() throws IOException {
    String diagram = Files.exists(DIAGRAM) ? Files.readString(DIAGRAM) : "";

    List<String> problems = code.differencesFrom(drawnPackages(diagram), drawnArrows(diagram));
    if (diagram.isEmpty()) problems.add(0, "Diagram not found: " + DIAGRAM.toAbsolutePath());

    if (!problems.isEmpty()) {
      Path generated = Path.of(GENERATED);
      Files.createDirectories(generated.getParent());
      Files.writeString(generated, render(code.packages, code.arrows));
      fail(problems.size() + " difference(s) between " + DIAGRAM + " and the code:\n  " + String.join("\n  ", problems)
           + "\nThe diagram as the code really is: " + generated.toAbsolutePath());
    }
  }

  // ---------- the diagram (Mermaid flowchart) ----------
  //   subgraph application["application"]       a package with sub-packages: the box around them
  //     application_dto["dto"]                  a package: id["name"], the name continues the box's name
  //   end
  //   application_dto --> domain_model          a dependency, between ids; a box's id points at the box itself
  //   linkStyle 3,7 stroke:red                  arrows no. 3 and 7 (counted from 0, top to bottom) are red

  private static final Pattern NODE = Pattern.compile("^\\s*(subgraph\\s+)?(\\w+)\\[\"([\\w.]+)\"]\\s*$");
  private static final Pattern LINK = Pattern.compile("^\\s*(\\w+)\\s+[-.=]+>\\s+(\\w+)\\s*$", Pattern.MULTILINE);
  private static final Pattern RED_LINKS = Pattern.compile("^\\s*linkStyle\\s+([\\d,]+)\\s+.*stroke:\\s*red", Pattern.MULTILINE);

  private static Map<String, String> packageNamesById(String diagram) {
    Map<String, String> names = new LinkedHashMap<>();
    Deque<String> boxes = new ArrayDeque<>();
    for (String line : diagram.lines().toList()) {
      Matcher m = NODE.matcher(line);
      if (m.matches()) {
        String name = boxes.isEmpty() ? m.group(3) : boxes.peek() + "." + m.group(3);
        names.put(m.group(2), name);
        if (m.group(1) != null) boxes.push(name);
      } else if (line.strip().equals("end")) {
        boxes.pop();
      } else if (line.strip().startsWith("subgraph")) {
        throw new IllegalArgumentException("Write a box as: subgraph id[\"name\"], not: " + line.strip());
      }
    }
    return names;
  }

  private static Set<String> drawnPackages(String diagram) {
    return new TreeSet<>(packageNamesById(diagram).values());
  }

  private static Set<Arrow> drawnArrows(String diagram) {
    Map<String, String> names = packageNamesById(diagram);
    Set<Integer> redIndexes = RED_LINKS.matcher(diagram).results()
        .flatMap(m -> Arrays.stream(m.group(1).split(",")))
        .map(Integer::valueOf).collect(toSet());
    Set<Arrow> arrows = new LinkedHashSet<>();
    Matcher m = LINK.matcher(diagram);
    for (int index = 0; m.find(); index++) {
      arrows.add(new Arrow(names.getOrDefault(m.group(1), m.group(1)), names.getOrDefault(m.group(2), m.group(2)), redIndexes.contains(index)));
    }
    return arrows;
  }

  private static String render(Set<String> packages, Set<Arrow> arrows) {
    StringBuilder mermaid = new StringBuilder("""
        %% Packages of clean-application under victor.training.clean, and how they depend on each other.
        %% A package with sub-packages is the box around them. Red arrows = part of a dependency cycle.
        %% Kept in sync by PackageDiagramTest.
        flowchart LR
        """);
    packages.stream()
        .collect(groupingBy(p -> p.split("\\.")[0], TreeMap::new, toList()))
        .forEach((box, members) -> {
          if (members.size() == 1) {
            mermaid.append("  ").append(id(members.get(0))).append("[\"").append(members.get(0)).append("\"]\n");
          } else {
            mermaid.append("  subgraph ").append(box).append("[\"").append(box).append("\"]\n");
            members.stream().filter(p -> !p.equals(box)).forEach(p ->
                mermaid.append("    ").append(id(p)).append("[\"").append(p.substring(box.length() + 1)).append("\"]\n"));
            mermaid.append("  end\n");
          }
        });
    mermaid.append("\n");
    List<Integer> red = new ArrayList<>();
    int index = 0;
    for (Arrow arrow : arrows) {
      mermaid.append("  ").append(id(arrow.from())).append(" --> ").append(id(arrow.to())).append("\n");
      if (arrow.red()) red.add(index);
      index++;
    }
    if (!red.isEmpty()) {
      mermaid.append("\n  linkStyle ").append(red.stream().map(String::valueOf).collect(joining(",")))
          .append(" stroke:red,stroke-width:3px\n");
    }
    return mermaid.toString();
  }

  private static String id(String packageName) {
    return packageName.replace('.', '_');
  }
}
