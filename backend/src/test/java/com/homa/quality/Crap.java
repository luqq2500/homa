package com.homa.quality;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * The CRAP index of plan §7: complexity² × (1 − coverage)³ + complexity, per method, from JaCoCo's instruction
 * coverage. A method of complexity 5 passes only when fully covered; a method with any branch fails untested.
 */
final class Crap {

    static final double LIMIT = 6;

    record Method(String name, int complexity, double coverage) {
        double crap() {
            return complexity * complexity * Math.pow(1 - coverage, 3) + complexity;
        }
    }

    private Crap() {}

    static List<Method> methodsIn(Path jacocoXml) {
        return methodsIn(XmlFiles.parse(jacocoXml));
    }

    static List<Method> methodsIn(Document report) {
        List<Method> methods = new ArrayList<>();
        NodeList classes = report.getElementsByTagName("class");
        for (int i = 0; i < classes.getLength(); i++) {
            Element type = (Element) classes.item(i);
            for (Node child = type.getFirstChild(); child != null; child = child.getNextSibling()) {
                if (child instanceof Element method && method.getTagName().equals("method")) {
                    toMethod(type.getAttribute("name"), method, methods);
                }
            }
        }
        return methods;
    }

    private static void toMethod(String owner, Element method, List<Method> into) {
        int[] instructions = counter(method, "INSTRUCTION");
        int[] complexity = counter(method, "COMPLEXITY");
        if (instructions == null || complexity == null) {
            return; // abstract: nothing to run
        }
        double coverage = (double) instructions[1] / (instructions[0] + instructions[1]);
        into.add(new Method(owner.replace('/', '.') + "." + method.getAttribute("name"), complexity[0] + complexity[1], coverage));
    }

    /** {missed, covered} of a method's counter, or null if it has none. */
    private static int[] counter(Element method, String type) {
        for (Node child = method.getFirstChild(); child != null; child = child.getNextSibling()) {
            if (child instanceof Element counter && counter.getTagName().equals("counter") && counter.getAttribute("type").equals(type)) {
                return new int[] {Integer.parseInt(counter.getAttribute("missed")), Integer.parseInt(counter.getAttribute("covered"))};
            }
        }
        return null;
    }

    /** The methods at or above the limit, worst first, described for a person to act on. */
    static List<String> violations(List<Method> methods) {
        return methods.stream()
                .filter(m -> m.crap() >= LIMIT)
                .sorted(Comparator.comparingDouble(Method::crap).reversed())
                .map(m -> String.format("%s: CRAP %.1f (complexity %d, %.0f%% covered) must be below %.0f",
                        m.name(), m.crap(), m.complexity(), m.coverage() * 100, LIMIT))
                .toList();
    }
}
