package victor.training.clean;

import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import victor.training.clean.PackageGraph.Arrow;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.fail;

/**
 * Proves that the hand-laid-out draw.io diagram is in perfect sync with the code. A .drawio.png is a normal picture
 * that also carries the diagram's XML in a hidden text chunk: this test reads the XML, never the pixels.
 * So move boxes and lines around freely in draw.io: only what is drawn counts, not where.
 * <ul>
 *   <li>every box is a package, named by its label; a box inside another box continues its name (application > dto)</li>
 *   <li>every arrow connects two boxes and is a real dependency; every real dependency is an arrow</li>
 *   <li>an arrow is red (strokeColor=#FF0000) exactly when it is part of a dependency cycle</li>
 *   <li>free text (the "Text" shape) is ignored: use it for titles and notes</li>
 * </ul>
 * This test never rewrites the diagram: on failure it lists what to add, remove or recolour by hand.
 */
class PackageDrawioDiagramTest {
  private static final Path DIAGRAM = Path.of("src/main/java/victor/training/clean/package-dependencies.drawio.png");

  private final PackageGraph code = new PackageGraph();

  @Test
  void diagram_is_in_sync_with_the_code() throws Exception {
    List<Element> cells = cells(diagramXml(Files.readAllBytes(DIAGRAM)));
    Map<String, String> packageById = packageNamesById(cells);
    List<String> problems = new ArrayList<>();
    Set<Arrow> drawnArrows = new LinkedHashSet<>();
    for (Element cell : cells) {
      if (!cell.getAttribute("edge").equals("1")) continue;
      String from = packageById.get(cell.getAttribute("source"));
      String to = packageById.get(cell.getAttribute("target"));
      if (from == null || to == null) {
        problems.add("Arrow not attached to a box at both ends: " + (from == null ? "?" : from) + " --> " + (to == null ? "?" : to));
      } else {
        drawnArrows.add(new Arrow(from, to, isRed(cell.getAttribute("style"))));
      }
    }
    problems.addAll(code.differencesFrom(new TreeSet<>(packageById.values()), drawnArrows));

    if (!problems.isEmpty()) {
      fail(problems.size() + " difference(s) between " + DIAGRAM + " and the code. Fix them in draw.io:\n  " + String.join("\n  ", problems));
    }
  }

  // ---------- the diagram's model ----------

  private static Map<String, String> packageNamesById(List<Element> cells) {
    Map<String, Element> boxes = new LinkedHashMap<>();
    for (Element cell : cells) {
      boolean freeText = cell.getAttribute("style").startsWith("text;");
      if (cell.getAttribute("vertex").equals("1") && !freeText && !label(cell).isEmpty()) {
        boxes.put(cell.getAttribute("id"), cell);
      }
    }
    Map<String, String> names = new LinkedHashMap<>();
    boxes.forEach((id, box) -> {
      String name = label(box);
      for (Element parent = boxes.get(box.getAttribute("parent")); parent != null; parent = boxes.get(parent.getAttribute("parent"))) {
        name = label(parent) + "." + name;
      }
      names.put(id, name);
    });
    return names;
  }

  /** draw.io labels may be HTML: <b>dto</b> */
  private static String label(Element cell) {
    return cell.getAttribute("value").replaceAll("<[^>]*>", "").replace("&nbsp;", " ").strip();
  }

  private static boolean isRed(String style) {
    String lower = style.toLowerCase();
    return lower.contains("strokecolor=#ff0000") || lower.contains("strokecolor=red");
  }

  // ---------- from PNG to XML ----------

  /** @return the mxCell elements of the diagram hidden in the PNG's text chunk */
  private static List<Element> cells(String xml) throws Exception {
    Document document = parse(xml);
    NodeList diagrams = document.getElementsByTagName("diagram");
    if (diagrams.getLength() > 0 && document.getElementsByTagName("mxGraphModel").getLength() == 0) {
      // older draw.io: the page is deflated + base64 inside <diagram>
      byte[] deflated = Base64.getDecoder().decode(diagrams.item(0).getTextContent().strip());
      byte[] inflated = new InflaterInputStream(new ByteArrayInputStream(deflated), new Inflater(true)).readAllBytes();
      document = parse(URLDecoder.decode(new String(inflated, UTF_8), UTF_8));
    }
    NodeList nodes = document.getElementsByTagName("mxCell");
    List<Element> cells = new ArrayList<>();
    for (int i = 0; i < nodes.getLength(); i++) cells.add((Element) nodes.item(i));
    return cells;
  }

  private static Document parse(String xml) throws Exception {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
  }

  /** A PNG is a list of chunks; draw.io keeps its XML in a tEXt/zTXt chunk named mxfile or mxGraphModel. */
  private static String diagramXml(byte[] png) throws Exception {
    DataInputStream in = new DataInputStream(new ByteArrayInputStream(png));
    in.skipBytes(8); // PNG signature
    while (in.available() > 0) {
      int length = in.readInt();
      String type = new String(in.readNBytes(4), ISO_8859_1);
      byte[] data = in.readNBytes(length);
      in.skipBytes(4); // CRC
      if (!type.equals("tEXt") && !type.equals("zTXt")) continue;
      int keywordEnd = 0;
      while (data[keywordEnd] != 0) keywordEnd++;
      String keyword = new String(data, 0, keywordEnd, ISO_8859_1);
      if (!keyword.equals("mxfile") && !keyword.equals("mxGraphModel")) continue;
      byte[] text = type.equals("tEXt")
          ? Arrays.copyOfRange(data, keywordEnd + 1, data.length)
          : new InflaterInputStream(new ByteArrayInputStream(data, keywordEnd + 2, data.length - keywordEnd - 2)).readAllBytes();
      String xml = new String(text, UTF_8);
      return xml.startsWith("%3C") ? URLDecoder.decode(xml, UTF_8) : xml;
    }
    throw new IllegalArgumentException("No draw.io diagram inside " + DIAGRAM + ": save it from draw.io as 'Editable Bitmap Image' (.drawio.png)");
  }
}
