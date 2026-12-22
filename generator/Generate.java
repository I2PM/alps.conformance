import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.i2pm.alps.api.*;
import net.i2pm.alps.sisi.ModelCheck;
import net.i2pm.alps.sisi.ModelCheckOptions;
import net.i2pm.alps.sisi.Reports;
import net.i2pm.alps.sisi.SiSi;
import net.i2pm.alps.sisi.SimulationResult;
import net.i2pm.alps.snapshot.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.Stream;

/**
 * Writes the expected results of the conformance suite with the reference implementation, alps.java.api and alps-sisi
 * (see FORMAT.md). Run from the suite's folder with the released jars:
 *
 * <pre>java -cp "alps-java-api-1.1.0-all.jar;alps-sisi-0.1.0.jar" generator/Generate.java .</pre>
 *
 * (on Linux and macOS separate the jars with ':'). It rewrites expected/ completely. With
 * {@code --models <folder> <out>} it writes the expected results of any folder of models into {@code out} instead.
 */
public class Generate {

    static final Map<String, String> PREFIXES = Map.of(
            "pass:", "http://www.i2pm.net/standard-pass-ont#",
            "alps:", "http://www.imi.kit.edu/abstract-pass-ont#",
            "xsd:", "http://www.w3.org/2001/XMLSchema#",
            "rdf:", "http://www.w3.org/1999/02/22-rdf-syntax-ns#",
            "rdfs:", "http://www.w3.org/2000/01/rdf-schema#",
            "owl:", "http://www.w3.org/2002/07/owl#");

    public static void main(String[] args) throws Exception {
        if (args.length == 3 && args[0].equals("--models")) {
            // expected results for any folder of models (e.g. real models that are not part of the suite)
            Path models = Path.of(args[1]).toAbsolutePath().normalize();
            Path out = Path.of(args[2]).toAbsolutePath().normalize();
            List<Path> files;
            try (Stream<Path> walk = Files.walk(models)) {
                files = walk.filter(Files::isRegularFile).filter(Generate::isModelFile).sorted().toList();
            }
            for (Path model : files) writeModel(model, out.resolve(models.relativize(model).toString().replace('\\', '/')));
            return;
        }
        Path suite = Path.of(args.length > 0 ? args[0] : ".").toAbsolutePath().normalize();
        Path expected = suite.resolve("expected");
        deleteRecursively(expected);
        List<Path> models;
        try (Stream<Path> walk = Files.walk(suite.resolve("models"))) {
            models = walk.filter(Files::isRegularFile).sorted().toList();
        }
        for (Path model : models) {
            Path out = expected.resolve(suite.resolve("models").relativize(model).toString().replace('\\', '/'));
            writeModel(model, out);
            System.out.println("expected for " + suite.relativize(model));
        }
        List<Path> scenarios;
        try (Stream<Path> walk = Files.list(suite.resolve("scenarios"))) {
            scenarios = walk.filter(p -> p.toString().endsWith(".json")).sorted().toList();
        }
        for (Path scenario : scenarios) {
            String name = scenario.getFileName().toString().replace(".json", "");
            PassDocument doc = runScenario(suite, scenario);
            Path dir = expected.resolve("scenarios");
            Files.createDirectories(dir);
            writeSortedNTriples(doc, dir.resolve(name + ".as-stated.nt"), SaveOptions.defaults().linksAsStated());
            writeSortedNTriples(doc, dir.resolve(name + ".both-directions.nt"), SaveOptions.defaults());
            writeCanonical(doc, dir.resolve(name + ".canonical.ttl"));
            System.out.println("expected for scenario " + name);
        }
        List<Path> merges;
        try (Stream<Path> walk = Files.list(suite.resolve("merges"))) {
            merges = walk.filter(Files::isDirectory).sorted().toList();
        }
        for (Path merge : merges) {
            Path out = expected.resolve("merges").resolve(merge.getFileName().toString());
            Files.createDirectories(out);
            List<String> conflicts = new ArrayList<>();
            try {
                PassMerge.Result result = PassMerge.threeWay(mergeInput(merge, "base"), mergeInput(merge, "ours"),
                        mergeInput(merge, "theirs"));
                writeCanonical(result.merged(), out.resolve("merged.ttl"));
                for (PassMerge.Conflict c : result.conflicts()) conflicts.add(c.text());
            } catch (IllegalArgumentException refused) {
                conflicts = List.of("refused");
            }
            write(out.resolve("conflicts.txt"), conflicts);
            System.out.println("expected for merge " + merge.getFileName());
        }
    }

    /** base.*, ours.* or theirs.* of a merge case; an empty file is an empty document. */
    static PassDocument mergeInput(Path merge, String name) throws IOException {
        try (Stream<Path> files = Files.list(merge)) {
            Path file = files.filter(f -> f.getFileName().toString().startsWith(name + ".")).findFirst()
                    .orElseThrow(() -> new IOException("no " + name + ".* in " + merge));
            if (Files.size(file) > 0) return PassDocument.load(file);
            // an empty document: no statements at all
            return PassDocument.load(new java.io.ByteArrayInputStream(new byte[0]), RdfFormat.N_TRIPLES,
                    file.toUri().toString());
        }
    }

    // ---------------------------------------------------------------- models

    static void writeModel(Path file, Path out) throws IOException {
        Files.createDirectories(out);
        PassDocument doc;
        try {
            doc = PassDocument.load(file);
        } catch (Exception e) {
            write(out.resolve("reading.txt"), List.of("unreadable"));
            return;
        }
        List<String> issues = new ArrayList<>();
        for (LoadIssue i : doc.loadIssues()) {
            issues.add(i.kind() + " " + i.line() + " " + i.occurrences() + " | " + oneLine(i.message()));
        }
        write(out.resolve("load-issues.txt"), issues);
        write(out.resolve("reading.txt"), reading(doc));
        write(out.resolve("validation.txt"), validation(doc));
        String hash;
        try {
            hash = doc.contentHash();
        } catch (IllegalArgumentException refused) {
            hash = "refused";   // blank nodes that are not trees: no canonical form
        }
        if (!hash.equals("refused")) writeCanonical(doc, out.resolve("canonical.ttl"));
        write(out.resolve("content-hash.txt"), List.of(hash));
        List<String> snapshots = new ArrayList<>();
        List<PassProcessModel> models = doc.processModels();
        for (PassProcessModel m : models) snapshots.addAll(snapshot(m));
        write(out.resolve("snapshot.txt"), snapshots);
        for (PassProcessModel m : models) {
            Path dir = out.resolve(models.size() == 1 ? "sisi" : "sisi-" + safe(m.id().orElse(m.iri())));
            Files.createDirectories(dir);
            SimulationResult result = SiSi.run(m);
            Files.writeString(dir.resolve("subjects.csv"), Reports.subjectsCsv(result), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("end-states.csv"), Reports.endStatesCsv(result), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("findings.csv"), Reports.findingsCsv(result), StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("model-check.json"), ModelCheck.run(m).toJson(), StandardCharsets.UTF_8);
            // validation.txt above validated the unchanged document already: the model check reuses that result
            Files.writeString(dir.resolve("model-check-validated.json"),
                    ModelCheck.run(m, ModelCheckOptions.defaults().withValidation()).toJson(), StandardCharsets.UTF_8);
        }
    }

    static List<String> reading(PassDocument doc) {
        List<String> out = new ArrayList<>();
        for (PassProcessModel m : doc.processModels()) {
            out.add("model " + m.iri() + label(m));
            for (ModelLayer l : m.layers()) {
                out.add("  layer " + l.iri() + " kind=" + l.kind() + " priority=" + num(l.priority())
                        + " extends=" + iris(l.extendedLayers()));
            }
            for (Subject s : m.subjects()) {
                out.add("  subject " + s.iri() + label(s) + " kind=" + s.kind() + " start=" + s.isStartSubject()
                        + " extends=" + iri(s.extendedSubject()) + " max=" + num(s.maximumInstances()));
                for (SubjectBehavior b : s.behaviors()) {
                    out.add("    behavior " + b.iri() + " kind=" + b.kind() + " initial=" + iri(b.initialState())
                            + " ends=" + iris(b.endStates()));
                    for (State st : b.states()) {
                        out.add("      state " + st.iri() + label(st) + " kind=" + st.kind() + " initial="
                                + st.isInitialState() + " end=" + st.isEndState() + " out="
                                + iris(st.outgoingTransitions()));
                    }
                    for (Transition t : b.transitions()) {
                        out.add("      transition " + t.iri() + " kind=" + t.kind() + " alps=" + t.alpsType()
                                + " source=" + iri(t.source()) + " target=" + iri(t.target()) + " condition="
                                + t.condition().map(c -> c.kind().toString()).orElse("-") + " message="
                                + iri(t.messageType()) + " partner=" + iri(t.partner()) + " timeout="
                                + t.timeout().orElse("-"));
                    }
                }
            }
            for (MessageSpecification ms : m.messageSpecifications()) out.add("  message " + ms.iri() + label(ms));
            for (MessageExchange x : m.messageExchanges()) {
                out.add("  exchange " + x.iri() + " sender=" + iri(x.sender()) + " receiver=" + iri(x.receiver())
                        + " message=" + iri(x.messageType()));
            }
        }
        return out;
    }

    static List<String> validation(PassDocument doc) {
        List<String> out = new ArrayList<>();
        for (ValidationIssue i : doc.validate().issues()) {
            out.add(i.severity() + " " + i.rule() + " " + i.elementIri() + " | " + oneLine(i.message()));
        }
        return out;
    }

    static List<String> snapshot(PassProcessModel m) {
        List<String> out = new ArrayList<>();
        ProcessSnapshot snap = m.snapshot();
        out.add("snapshot " + m.iri() + " size=" + snap.size() + " start=" + snaps(snap.startSubjects()));
        for (SubjectSnapshot s : snap.subjects()) {
            out.add("  subject " + s.iri() + " kind=" + s.kind() + " base=" + snap(s.baseBehavior()) + " behaviors="
                    + snaps(s.behaviors()) + " in=" + snaps(s.incomingMessageExchanges()) + " out="
                    + snaps(s.outgoingMessageExchanges()) + " refs=" + snap(s.referencedSubject()));
            for (SubjectBehaviorSnapshot b : s.behaviors()) {
                out.add("    behavior " + b.iri() + " initial=" + snap(b.initialState()) + " ends="
                        + snaps(b.endStates()) + " states=" + b.states().size() + " transitions="
                        + b.transitions().size());
                for (StateSnapshot st : b.states()) {
                    out.add("      state " + st.iri() + " containing=" + snap(st.containingState()) + " inner="
                            + snaps(st.innerStates()) + " initialInner=" + snap(st.initialInnerState()) + " out="
                            + snaps(st.outgoingTransitions()) + " in=" + snaps(st.incomingTransitions()));
                }
                for (TransitionSnapshot t : b.transitions()) {
                    out.add("      transition " + t.iri() + " source=" + snap(t.source()) + " target="
                            + snap(t.target()) + " message=" + snap(t.messageType()) + " partner=" + snap(t.partner())
                            + " exchange=" + snap(t.messageExchange()) + " duration="
                            + t.timeoutDuration().map(Object::toString).orElse("-"));
                    if (t.isSend()) out.add("        receives=" + snaps(snap.matchingReceives(t)));
                    if (t.isReceive()) out.add("        sends=" + snaps(snap.matchingSends(t)));
                }
            }
        }
        return out;
    }

    // ---------------------------------------------------------------- editing scenarios

    static PassDocument runScenario(Path suite, Path scenario) throws Exception {
        JsonObject json = JsonParser.parseString(Files.readString(scenario)).getAsJsonObject();
        PassDocument doc = null;
        for (JsonElement stepElement : json.getAsJsonArray("steps")) {
            JsonObject step = stepElement.getAsJsonObject();
            String op = step.get("op").getAsString();
            if (op.equals("create_document")) {
                doc = PassDocument.create(str(step, "base"));
                continue;
            }
            if (op.equals("load")) {
                doc = PassDocument.load(suite.resolve(str(step, "file")));
                continue;
            }
            PassDocument d = doc;
            java.util.function.Function<String, PassElement> el = key -> d.elementById(str(step, key)).orElseThrow(
                    () -> new IllegalArgumentException(op + ": no element with ID " + str(step, key)));
            switch (op) {
                case "create_process_model" -> doc.createProcessModel(str(step, "id"));
                case "create_layer" -> ((PassProcessModel) el.apply("in")).createLayer(str(step, "id"),
                        ModelLayer.Kind.valueOf(opt(step, "kind", "STANDARD")));
                case "create_subject" -> ((InteractionContainer) el.apply("in")).createSubject(str(step, "id"),
                        Subject.Kind.valueOf(opt(step, "kind", "FULLY_SPECIFIED")));
                case "create_message_specification" ->
                        ((InteractionContainer) el.apply("in")).createMessageSpecification(str(step, "id"));
                case "create_message_exchange" -> ((InteractionContainer) el.apply("in")).createMessageExchange(
                        str(step, "id"), (Subject) el.apply("sender"), (Subject) el.apply("receiver"),
                        (MessageSpecification) el.apply("message"));
                case "create_base_behavior" -> ((Subject) el.apply("subject")).createBaseBehavior(str(step, "id"));
                case "create_behavior" -> ((Subject) el.apply("subject")).createBehavior(str(step, "id"),
                        SubjectBehavior.Kind.valueOf(str(step, "kind")));
                case "create_state" -> ((SubjectBehavior) el.apply("behavior")).createState(str(step, "id"),
                        State.Kind.valueOf(str(step, "kind")));
                case "create_transition" -> {
                    SubjectBehavior b = (SubjectBehavior) el.apply("behavior");
                    State source = (State) el.apply("source");
                    State target = (State) el.apply("target");
                    if (step.has("kind")) {
                        b.createTransition(str(step, "id"), source, target, Transition.Kind.valueOf(str(step, "kind")));
                    } else {
                        b.createTransition(str(step, "id"), source, target);
                    }
                }
                case "set_priority" -> {
                    PassElement e = el.apply("element");
                    int value = step.get("value").getAsInt();
                    if (e instanceof ModelLayer l) l.setPriority(value);
                    else if (e instanceof SubjectBehavior b) b.setPriority(value);
                    else ((Transition) e).setPriority(value);
                }
                case "set_start_subject" -> ((Subject) el.apply("element")).setStartSubject(bool(step));
                case "set_maximum_instances" ->
                        ((Subject) el.apply("element")).setMaximumInstances(step.get("value").getAsInt());
                case "set_extended_subject" ->
                        ((Subject) el.apply("element")).setExtendedSubject((Subject) el.apply("target"));
                case "set_referenced_subject" ->
                        ((Subject) el.apply("element")).setReferencedSubject((Subject) el.apply("target"));
                case "set_initial_state" -> ((State) el.apply("element")).setInitialState(bool(step));
                case "set_end_state" -> ((State) el.apply("element")).setEndState(bool(step));
                case "set_source" -> ((Transition) el.apply("element")).setSource((State) el.apply("target"));
                case "set_target" -> ((Transition) el.apply("element")).setTarget((State) el.apply("target"));
                case "set_message" -> ((Transition) el.apply("transition")).setMessage((Subject) el.apply("partner"),
                        (MessageSpecification) el.apply("message"));
                case "set_timeout" -> ((Transition) el.apply("transition")).setTimeout(Duration.parse(str(step, "duration")));
                case "set_sender" -> ((MessageExchange) el.apply("element")).setSender((Subject) el.apply("target"));
                case "set_receiver" -> ((MessageExchange) el.apply("element")).setReceiver((Subject) el.apply("target"));
                case "set_message_type" -> ((MessageExchange) el.apply("element"))
                        .setMessageType((MessageSpecification) el.apply("target"));
                case "set_id" -> el.apply("element").setId(str(step, "value"));
                case "set_label" -> el.apply("element").setLabel(str(step, "text"), opt(step, "language", ""));
                case "set_comment" -> el.apply("element").setComment(str(step, "text"));
                case "set_value" -> {
                    PassElement e = el.apply("element");
                    if (step.has("datatype")) {
                        e.setValue(iri(str(step, "property")), str(step, "value"), iri(str(step, "datatype")));
                    } else {
                        e.setValue(iri(str(step, "property")), str(step, "value"));
                    }
                }
                case "add_related" -> el.apply("element").addRelated(iri(str(step, "property")), el.apply("target"));
                case "remove_related" -> el.apply("element").removeRelated(iri(str(step, "property")), el.apply("target"));
                case "add_type" -> el.apply("element").addType(iri(str(step, "type")));
                case "remove_type" -> el.apply("element").removeType(iri(str(step, "type")));
                case "delete" -> el.apply("element").delete();
                default -> throw new IllegalArgumentException("unknown operation " + op);
            }
        }
        return doc;
    }

    static void writeSortedNTriples(PassDocument doc, Path file, SaveOptions options) throws IOException {
        Path tmp = Files.createTempFile("scenario", ".nt");
        doc.save(tmp, options);
        List<String> lines = Files.readAllLines(tmp, StandardCharsets.UTF_8).stream()
                .filter(l -> !l.isBlank()).distinct().sorted().toList();
        Files.delete(tmp);
        write(file, lines);
    }

    // ---------------------------------------------------------------- helpers

    static boolean isModelFile(Path p) {
        String n = p.getFileName().toString().toLowerCase(java.util.Locale.ROOT);
        return Stream.of(".owl", ".rdf", ".xml", ".ttl", ".nt", ".jsonld", ".json").anyMatch(n::endsWith);
    }

    static String str(JsonObject o, String key) {
        return o.get(key).getAsString();
    }

    static String opt(JsonObject o, String key, String fallback) {
        return o.has(key) ? o.get(key).getAsString() : fallback;
    }

    static boolean bool(JsonObject o) {
        return o.get("value").getAsBoolean();
    }

    static String iri(String text) {
        for (var e : PREFIXES.entrySet()) {
            if (text.startsWith(e.getKey())) return e.getValue() + text.substring(e.getKey().length());
        }
        return text;
    }

    /** The document in canonical Turtle, byte for byte as the library writes it. */
    static void writeCanonical(PassDocument doc, Path file) throws IOException {
        java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
        doc.save(bytes, RdfFormat.CANONICAL_TURTLE);
        Files.write(file, bytes.toByteArray());
    }

    static String label(PassElement e) {
        return e.label().map(l -> " \"" + oneLine(l) + "\"").orElse("");
    }

    static String iri(Optional<? extends PassElement> e) {
        return e.map(PassElement::iri).orElse("-");
    }

    static String iris(List<? extends PassElement> list) {
        return "[" + String.join(",", list.stream().map(PassElement::iri).toList()) + "]";
    }

    static String snap(Optional<? extends ElementSnapshot> e) {
        return e.map(ElementSnapshot::iri).orElse("-");
    }

    static String snaps(List<? extends ElementSnapshot> list) {
        return "[" + String.join(",", list.stream().map(ElementSnapshot::iri).toList()) + "]";
    }

    static String num(OptionalInt n) {
        return n.isPresent() ? String.valueOf(n.getAsInt()) : "-";
    }

    static String oneLine(String s) {
        return s.replace("\r", " ").replace("\n", " ");
    }

    static String safe(String name) {
        String local = name.substring(Math.max(name.lastIndexOf('#'), name.lastIndexOf('/')) + 1);
        return local.replaceAll("[^A-Za-z0-9_-]", "_");
    }

    static void write(Path file, List<String> lines) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, lines.isEmpty() ? "" : String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    static void deleteRecursively(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path p : walk.sorted(Comparator.reverseOrder()).toList()) Files.delete(p);
        }
    }
}
