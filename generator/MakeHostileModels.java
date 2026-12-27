import net.i2pm.alps.api.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes models/hostile/: small files made to use up memory, to crash a parser, or to make the reader contact another
 * computer, and next to each a file that just stays within the limit (see FORMAT.md, "Limits"). Run once when they
 * change, then Generate.java for the expected results:
 * java -cp "alps-java-api-<version>-all.jar" generator/MakeHostileModels.java .
 */
public class MakeHostileModels {

    static final String RDF = "http://www.w3.org/1999/02/22-rdf-syntax-ns#";
    static final String ROOT = "<rdf:RDF xmlns:rdf=\"" + RDF + "\" xmlns:rdfs=\"http://www.w3.org/2000/01/rdf-schema#\""
            + " xmlns:owl=\"http://www.w3.org/2002/07/owl#\" xmlns:x=\"http://example.org/x#\" xml:base=\"http://example.org/hostile\">\n";
    static Path dir;

    public static void main(String[] args) throws IOException {
        dir = Path.of(args.length > 0 ? args[0] : ".").resolve("models").resolve("hostile");
        Files.createDirectories(dir);

        // entities: each level repeats the one before ten times, 3 billion characters at the end
        StringBuilder levels = new StringBuilder("<!ENTITY a0 \"lol\">\n");
        for (int i = 1; i <= 9; i++) levels.append("<!ENTITY a" + i + " \"" + ("&a" + (i - 1) + ";").repeat(10) + "\">\n");
        xml("entities-exponential", levels.toString(), label("&a9;"));
        xml("entities-exponential-in-attribute", levels.toString(), "<rdf:Description rdf:about=\"#A&a9;\"/>");
        xml("entities-repeated", "<!ENTITY b \"" + "b".repeat(20_000) + "\">\n", label("&b;".repeat(501)));
        xml("entities-repeated-within-limit", "<!ENTITY b \"" + "b".repeat(200) + "\">\n", label("&b;".repeat(500)));
        xml("entity-containing-itself", "<!ENTITY a \"&b;\">\n<!ENTITY b \"&a;\">\n", label("&a;"));
        xml("entities-20-levels", chain(20), label("&a19;"));
        xml("entities-21-levels", chain(21), label("&a20;"));
        // more references than Java 24's XML parser allows (2,500), as in models with many elements
        StringBuilder many = new StringBuilder();
        for (int i = 0; i < 1500; i++) many.append("<owl:NamedIndividual rdf:about=\"&m;E" + i + "\"><rdf:type rdf:resource=\"&owl;Thing\"/></owl:NamedIndividual>\n");
        xml("entities-many-references", "<!ENTITY m \"http://example.org/hostile#\">\n<!ENTITY owl \"http://www.w3.org/2002/07/owl#\">\n", many.toString());
        xml("entities-corner-cases", """
                <!-- <!ENTITY c "not a definition"> ]> -->
                <!ENTITY q "it's>first">
                <!ENTITY q "second-definition">
                <!ENTITY amp "&#38;#38;">
                <!ENTITY pc "100&#37;25&#38;amp;more">
                <!ENTITY nested "(&q;)">
                <!ENTITY unused SYSTEM "http://example.invalid/unused">
                """, "<!-- &nothing; -->\n" + label("<![CDATA[&q;]]> &q; &nested; &pc; &amp; &#38; &lt;")
                + "<rdf:Description rdf:about=\"#B\" rdfs:label=\"&nested; &pc; &gt;\" rdfs:comment='&q;'/>\n");
        // entities outside the document: never read
        xml("entity-external-file", "<!ENTITY e SYSTEM \"entity-external-file.owl\">\n", label("&e;"));
        xml("entity-external-address", "<!ENTITY e PUBLIC \"-//X//Y\" \"http://example.invalid/e\">\n", label("&e;"));
        write("dtd-external.owl", "<?xml version=\"1.0\"?>\n<!DOCTYPE rdf:RDF SYSTEM \"http://example.invalid/dtd\" [\n"
                + "<!ENTITY % p SYSTEM \"http://example.invalid/p\">\n%p;\n]>\n" + ROOT + label("read without its DTD") + "</rdf:RDF>\n");

        // nesting: the root element, and two elements per level
        xml("nested-100.owl", null, "<rdf:Description><x:p>".repeat(49) + "<rdf:Description/>" + "</x:p></rdf:Description>".repeat(49));
        xml("nested-101.owl", null, "<rdf:Description><x:p>".repeat(49) + "<rdf:Description><x:q>1</x:q></rdf:Description>" + "</x:p></rdf:Description>".repeat(49));
        write("nested-100.ttl", "<http://x/a> <http://x/p> " + "[ <http://x/p> ".repeat(100) + "1" + " ]".repeat(100) + " .\n");
        write("nested-101.ttl", "<http://x/a> <http://x/p> " + "[ <http://x/p> ".repeat(101) + "1" + " ]".repeat(101) + " .\n");
        write("nested-lists-101.ttl", "<http://x/a> <http://x/p> " + "(".repeat(101) + "1" + ")".repeat(101) + " .\n");
        write("nested-20000.ttl", "<http://x/a> <http://x/p> " + "[<x:p>".repeat(20_000) + "1" + "]".repeat(20_000) + " .\n");
        write("nested-60.jsonld", "{\"@id\":\"http://x/a\",\"http://x/p\":".repeat(60) + "1" + "}".repeat(60) + "\n");
        write("nested-61.jsonld", "{\"@id\":\"http://x/a\",\"http://x/p\":".repeat(61) + "1" + "}".repeat(61) + "\n");
        String brackets = "[{(<".repeat(200);
        write("brackets-in-text.ttl", "@prefix x: <http://x/> . # " + brackets + "\nx:a\\( x:p \"" + brackets + "\", '" + brackets
                + "\\'[', \"\"\"" + brackets + "\n\"\\\"[\"\"\", '''" + brackets + "''' ; x:q [ x:p ( 1 2 ) ] .\n");
        write("brackets-in-text.jsonld", "{\"@id\":\"http://x/a\",\"http://x/p\":\"" + brackets + "\\\"" + brackets + "\"}\n");
        // blank nodes nested deeply without any nesting in the text
        StringBuilder chain = new StringBuilder("<http://x/a> <http://x/p> _:b0 .\n");
        for (int i = 0; i < 2000; i++) chain.append("_:b" + i + " <http://x/p> _:b" + (i + 1) + " .\n");
        write("blank-node-chain.nt", chain.toString());

        // contexts outside the document: not loaded unless allowed
        write("context-external.jsonld", "{\"@context\":\"http://example.invalid/context\",\"@id\":\"http://x/a\",\"http://x/p\":\"v\"}\n");
        write("context-external-in-list.jsonld", "{\"@context\":[{\"p\":\"http://x/p\"},\"context.jsonld\"],\"@id\":\"http://x/a\",\"p\":\"v\"}\n");
        write("context-import.jsonld", "{\"@context\":{\"@version\":1.1,\"@import\":\"http://example.invalid/context\"},\"@id\":\"http://x/a\",\"http://x/p\":\"v\"}\n");

        // documents that end too early, and what some XML parsers read as less than it is
        String one = "<rdf:Description rdf:about=\"#A\"><rdfs:label>one</rdfs:label></rdf:Description>";
        write("cut-after-element.owl", ROOT + one + "\n");
        write("cut-in-tag.owl", ROOT + one + "<rdf:Descr");
        write("two-roots.owl", ROOT + one + "</rdf:RDF>\n<rdf:RDF xmlns:rdf=\"" + RDF + "\"/>\n");
        write("ampersand-alone.owl", ROOT + label("one & two") + "</rdf:RDF>\n");
        write("cut.ttl", "<http://x/a> <http://x/p> \"one\" .\n<http://x/b> <http://x/p>");
        write("cut.jsonld", "{\"@id\":\"http://x/a\",\"http://x/p\":\"v\"");
        write("text-around-cdata.owl", ROOT + label("1<![CDATA[x & <y>]]>2<!-- c -->3") + "</rdf:RDF>\n");

        // SiSi: 2^40 paths in the second subject; the subject after it is not simulated either
        PassDocument doc = PassDocument.create("http://example.org/hostile");
        PassProcessModel model = doc.createProcessModel("Model");
        ModelLayer layer = model.createLayer("Layer");
        behavior(layer, "Before", 2, 2);
        behavior(layer, "Choices", 40, 2);
        behavior(layer, "Later", 2, 1);
        doc.save(dir.resolve("paths-doubling.ttl"));
        // a path of 500 steps, and one of 501
        doc = PassDocument.create("http://example.org/hostile");
        layer = doc.createProcessModel("Model").createLayer("Layer");
        behavior(layer, "Steps500", 499, 1);
        behavior(layer, "Steps501", 500, 1);
        doc.save(dir.resolve("paths-long.ttl"));
        // subjects that extend each other, asked for an answer and for a message neither of them sends
        doc = PassDocument.create("http://example.org/hostile");
        layer = doc.createProcessModel("Model").createLayer("Layer");
        Subject caller = layer.createSubject("Caller");
        Subject a = layer.createSubject("A");
        Subject b = layer.createSubject("B");
        a.setExtendedSubject(b);
        b.setExtendedSubject(a);
        MessageSpecification question = layer.createMessageSpecification("Question");
        MessageSpecification answer = layer.createMessageSpecification("Answer");
        MessageSpecification news = layer.createMessageSpecification("News");
        SubjectBehavior sbd = caller.createBaseBehavior("SBD_Caller");
        State wait = sbd.createState("Wait", State.Kind.RECEIVE);
        State ask = sbd.createState("Ask", State.Kind.SEND);
        State listen = sbd.createState("Listen", State.Kind.RECEIVE);
        State end = sbd.createState("End", State.Kind.DO);
        end.setEndState(true);
        sbd.createTransition("NewsReceived", wait, ask).setMessage(b, news);
        sbd.createTransition("QuestionSent", ask, listen).setMessage(a, question);
        sbd.createTransition("AnswerReceived", listen, end).setMessage(a, answer);
        behavior(a.createBaseBehavior("SBD_A"), "A", 1, 1);
        behavior(b.createBaseBehavior("SBD_B"), "B", 1, 1);
        doc.save(dir.resolve("subjects-extending-each-other.ttl"));
        // texts a spreadsheet would run as formulas
        doc = PassDocument.create("http://example.org/hostile");
        layer = doc.createProcessModel("Model").createLayer("Layer");
        String[] texts = {"=1+1", "+1", "-1", "@SUM(1)", "=HYPERLINK(\"http://example.invalid/\";\"x\")", "1=1", "'=1"};
        for (int i = 0; i < texts.length; i++) {
            behavior(layer, "S" + i, 1, 1);
            doc.elementById("S" + i, Subject.class).orElseThrow().setLabel(texts[i], "en");
            doc.elementById("S" + i + "_1", State.class).orElseThrow().setLabel(texts[i], "en");
        }
        doc.save(dir.resolve("formulas-in-names.ttl"));
    }

    /** A subject with {@code length} transitions in a row, each {@code parallel} times. */
    static void behavior(ModelLayer layer, String name, int length, int parallel) {
        behavior(layer.createSubject(name).createBaseBehavior("SBD_" + name), name, length, parallel);
    }

    static void behavior(SubjectBehavior sbd, String name, int length, int parallel) {
        State previous = sbd.createState(name + "_0", State.Kind.DO);
        for (int i = 1; i <= length; i++) {
            State next = sbd.createState(name + "_" + i, State.Kind.DO);
            for (int k = 0; k < parallel; k++) sbd.createTransition(name + "_" + i + "_" + (char) ('a' + k), previous, next);
            previous = next;
        }
        previous.setEndState(true);
    }

    static String chain(int levels) {
        StringBuilder out = new StringBuilder("<!ENTITY a0 \"x\">\n");
        for (int i = 1; i < levels; i++) out.append("<!ENTITY a" + i + " \"&a" + (i - 1) + ";\">\n");
        return out.toString();
    }

    static String label(String text) {
        return "<rdf:Description rdf:about=\"#A\"><rdfs:label>" + text + "</rdfs:label></rdf:Description>\n";
    }

    static void xml(String name, String entities, String content) throws IOException {
        write(name.endsWith(".owl") ? name : name + ".owl", "<?xml version=\"1.0\"?>\n"
                + (entities == null ? "" : "<!DOCTYPE rdf:RDF [\n" + entities + "]>\n") + ROOT + content + "</rdf:RDF>\n");
    }

    static void write(String name, String text) throws IOException {
        Files.writeString(dir.resolve(name), text, StandardCharsets.UTF_8);
    }
}
