import java.io.File;
import java.util.ArrayList;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/**
 * CRAP gate: fails when any method's CRAP index is at or above the limit.
 * CRAP = complexity^2 * (1 - coverage)^3 + complexity, from the JaCoCo XML report.
 *
 * Run after `mvn verify`:  java scripts/CrapCheck.java target/site/jacoco/jacoco.xml 6
 */
public class CrapCheck {

    public static void main(String[] args) throws Exception {
        File report = new File(args.length > 0 ? args[0] : "target/site/jacoco/jacoco.xml");
        double limit = args.length > 1 ? Double.parseDouble(args[1]) : 6;

        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false);
        NodeList classes = factory.newDocumentBuilder().parse(report).getElementsByTagName("class");

        List<String> offenders = new ArrayList<>();
        int methods = 0;
        double worst = 0;
        for (int i = 0; i < classes.getLength(); i++) {
            Element type = (Element) classes.item(i);
            NodeList children = type.getElementsByTagName("method");
            for (int j = 0; j < children.getLength(); j++) {
                Element method = (Element) children.item(j);
                double[] instructions = counter(method, "INSTRUCTION");
                double[] complexity = counter(method, "COMPLEXITY");
                double total = instructions[0] + instructions[1];
                if (total == 0) {
                    continue;
                }
                double c = complexity[0] + complexity[1];
                double coverage = instructions[1] / total;
                double crap = c * c * Math.pow(1 - coverage, 3) + c;
                methods++;
                worst = Math.max(worst, crap);
                if (crap >= limit) {
                    offenders.add(String.format("  CRAP %.1f  %s.%s (complexity %.0f, coverage %.0f%%)",
                            crap, type.getAttribute("name").replace('/', '.'), method.getAttribute("name"),
                            c, coverage * 100));
                }
            }
        }

        System.out.printf("CRAP check: %d methods, worst %.1f, limit %s%n", methods, worst, limit);
        if (!offenders.isEmpty()) {
            offenders.forEach(System.out::println);
            System.exit(1);
        }
    }

    /** {missed, covered} for a counter type directly under the method. */
    private static double[] counter(Element method, String type) {
        NodeList counters = method.getChildNodes();
        for (int i = 0; i < counters.getLength(); i++) {
            if (counters.item(i) instanceof Element e && e.getTagName().equals("counter")
                    && e.getAttribute("type").equals(type)) {
                return new double[] {Double.parseDouble(e.getAttribute("missed")),
                        Double.parseDouble(e.getAttribute("covered"))};
            }
        }
        return new double[] {0, 0};
    }
}
