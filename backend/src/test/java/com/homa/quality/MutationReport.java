package com.homa.quality;

import java.nio.file.Path;
import org.w3c.dom.Element;
import org.w3c.dom.NodeList;

/** The totals of a PIT mutations.xml. Score is detected / all; test strength is detected / covered (plan §7). */
record MutationReport(int total, int detected, int noCoverage) {

    static MutationReport read(Path mutationsXml) {
        NodeList mutations = XmlFiles.parse(mutationsXml).getElementsByTagName("mutation");
        int detected = 0;
        int noCoverage = 0;
        for (int i = 0; i < mutations.getLength(); i++) {
            Element mutation = (Element) mutations.item(i);
            detected += mutation.getAttribute("detected").equals("true") ? 1 : 0;
            noCoverage += mutation.getAttribute("status").equals("NO_COVERAGE") ? 1 : 0;
        }
        return new MutationReport(mutations.getLength(), detected, noCoverage);
    }

    boolean isEmpty() {
        return total == 0;
    }

    double score() {
        return 100.0 * detected / total;
    }

    double testStrength() {
        return 100.0 * detected / (total - noCoverage);
    }
}
