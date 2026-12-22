import net.i2pm.alps.api.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Writes the inputs of the merge cases in merges/ (base, ours, theirs), built with alps.java.api. Run once when the
 * cases change, then Generate.java for the expected results:
 * java -cp "alps-java-api-<version>-all.jar" generator/MakeMergeCases.java .
 * The inputs use different formats on purpose: a merge compares statements, not text.
 */
public class MakeMergeCases {

    static final String BASE = "http://example.org/merge";
    static final String PASS = "http://www.i2pm.net/standard-pass-ont#";
    static final String ALPS = "http://www.imi.kit.edu/abstract-pass-ont#";

    public static void main(String[] args) throws IOException {
        Path merges = Path.of(args.length > 0 ? args[0] : ".").resolve("merges");

        // independent changes: ours renames, theirs inserts a state; inputs in RDF/XML and Turtle
        write(merges.resolve("independent-changes"), "base.ttl", base());
        PassDocument ours = base();
        get(ours, "Customer", Subject.class).setLabel("Client", "en");
        write(merges.resolve("independent-changes"), "ours.owl", ours);
        PassDocument theirs = base();
        SubjectBehavior sbd = get(theirs, "SBD_Customer", SubjectBehavior.class);
        State check = sbd.createState("Check", State.Kind.DO);
        Transition t = get(theirs, "Sent", Transition.class);
        State done = t.target().orElseThrow();
        t.setTarget(check);
        sbd.createTransition("Checked", check, done);
        write(merges.resolve("independent-changes"), "theirs.ttl", theirs);

        // both change the English label, theirs also adds a German one
        write(merges.resolve("label-conflict"), "base.ttl", base());
        ours = base();
        get(ours, "Customer", Subject.class).setLabel("Client", "en");
        write(merges.resolve("label-conflict"), "ours.ttl", ours);
        theirs = base();
        get(theirs, "Customer", Subject.class).setLabel("Buyer", "en");
        get(theirs, "Customer", Subject.class).setLabel("Kunde", "de");
        write(merges.resolve("label-conflict"), "theirs.jsonld", theirs);

        // both retarget a transition: a value conflict and a new validation error
        write(merges.resolve("target-conflict"), "base.ttl", base());
        ours = base();
        get(ours, "Sent", Transition.class).setTarget(get(ours, "SBD_Customer", SubjectBehavior.class)
                .createState("Wait", State.Kind.DO));
        write(merges.resolve("target-conflict"), "ours.ttl", ours);
        theirs = base();
        get(theirs, "Sent", Transition.class).setTarget(get(theirs, "SBD_Customer", SubjectBehavior.class)
                .createState("Pay", State.Kind.DO));
        write(merges.resolve("target-conflict"), "theirs.ttl", theirs);

        // ours deletes a state that theirs labels
        write(merges.resolve("deleted-and-changed"), "base.ttl", base());
        ours = base();
        get(ours, "Done", State.class).delete();
        write(merges.resolve("deleted-and-changed"), "ours.ttl", ours);
        theirs = base();
        get(theirs, "Done", State.class).setLabel("Finished", "en");
        write(merges.resolve("deleted-and-changed"), "theirs.nt", theirs);

        // ours is the base with links as stated only (no change); theirs changes a duration and the priority
        write(merges.resolve("link-directions"), "base.ttl", base());
        ByteArrayOutputStream asStated = new ByteArrayOutputStream();
        base().save(asStated, RdfFormat.N_TRIPLES, SaveOptions.defaults().linksAsStated());
        Files.createDirectories(merges.resolve("link-directions"));
        Files.write(merges.resolve("link-directions").resolve("ours.nt"), asStated.toByteArray());
        theirs = base();
        get(theirs, "Done", State.class).setValue(ALPS + "hasSimpleSimDurationMeanValue", "PT5M",
                "http://www.w3.org/2001/XMLSchema#dayTimeDuration");
        get(theirs, "SBD_Customer", SubjectBehavior.class).setPriority(2);
        write(merges.resolve("link-directions"), "theirs.ttl", theirs);

        // both change one duration differently: a literal value conflict
        PassDocument withDuration = base();
        get(withDuration, "Done", State.class).setValue(ALPS + "hasSimpleSimDurationMeanValue", "PT5M",
                "http://www.w3.org/2001/XMLSchema#dayTimeDuration");
        write(merges.resolve("duration-conflict"), "base.ttl", withDuration);
        ours = copy(withDuration);
        get(ours, "Done", State.class).setValue(ALPS + "hasSimpleSimDurationMeanValue", "PT10M",
                "http://www.w3.org/2001/XMLSchema#dayTimeDuration");
        write(merges.resolve("duration-conflict"), "ours.ttl", ours);
        theirs = copy(withDuration);
        get(theirs, "Done", State.class).setValue(ALPS + "hasSimpleSimDurationMeanValue", "PT1H",
                "http://www.w3.org/2001/XMLSchema#dayTimeDuration");
        write(merges.resolve("duration-conflict"), "theirs.ttl", theirs);

        // OWL restrictions (blank nodes): ours changes one, theirs relabels the class; the restriction of ours wins
        String restriction = """
                @prefix owl: <http://www.w3.org/2002/07/owl#> .
                @prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
                @prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
                <http://example.org/merge#OrderPayload> a owl:Class ; rdfs:label "%s"@en ;
                    rdfs:subClassOf [ a owl:Restriction ; owl:onProperty <http://example.org/merge#amount> ;
                        owl:qualifiedCardinality "%s"^^xsd:nonNegativeInteger ; owl:onDataRange xsd:integer ] .
                """;
        write(merges.resolve("blank-nodes"), "base.ttl", withExtra(base(), restriction.formatted("Order payload", "1")));
        write(merges.resolve("blank-nodes"), "ours.ttl", withExtra(base(), restriction.formatted("Order payload", "2")));
        write(merges.resolve("blank-nodes"), "theirs.owl", withExtra(base(), restriction.formatted("Payload", "1")));

        // no common base (git's add/add): both sides add the same model
        Files.createDirectories(merges.resolve("empty-base"));
        Files.writeString(merges.resolve("empty-base").resolve("base.ttl"), "");
        write(merges.resolve("empty-base"), "ours.ttl", base());
        write(merges.resolve("empty-base"), "theirs.owl", base());
        System.out.println("merge cases written to " + merges.toAbsolutePath());
    }

    /** The common model: a customer who sends an order to a shop and is done; the shop receives it. */
    static PassDocument base() {
        PassDocument doc = PassDocument.create(BASE);
        ModelLayer layer = doc.createProcessModel("OrderProcess").createLayer("Layer");
        Subject customer = layer.createSubject("Customer");
        customer.setLabel("Customer", "en");
        customer.setStartSubject(true);
        Subject shop = layer.createSubject("Shop");
        MessageSpecification order = layer.createMessageSpecification("Order");
        SubjectBehavior sbd = customer.createBaseBehavior("SBD_Customer");
        State send = sbd.createState("SendOrder", State.Kind.SEND);
        State done = sbd.createState("Done", State.Kind.DO);
        done.setEndState(true);
        sbd.createTransition("Sent", send, done).setMessage(shop, order);
        SubjectBehavior shopSbd = shop.createBaseBehavior("SBD_Shop");
        State receive = shopSbd.createState("Receive", State.Kind.RECEIVE);
        State end = shopSbd.createState("End", State.Kind.DO);
        end.setEndState(true);
        shopSbd.createTransition("Received", receive, end).setMessage(customer, order);
        return doc;
    }

    static PassDocument copy(PassDocument doc) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        doc.save(out, RdfFormat.N_TRIPLES);
        return PassDocument.load(new ByteArrayInputStream(out.toByteArray()), RdfFormat.N_TRIPLES, BASE);
    }

    static PassDocument withExtra(PassDocument doc, String turtle) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        doc.save(out, RdfFormat.TURTLE);
        String text = out.toString(StandardCharsets.UTF_8) + "\n" + turtle;
        return PassDocument.load(new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)), RdfFormat.TURTLE, BASE);
    }

    static <T extends PassElement> T get(PassDocument doc, String id, Class<T> kind) {
        return doc.elementById(id, kind).orElseThrow();
    }

    static void write(Path dir, String name, PassDocument doc) throws IOException {
        Files.createDirectories(dir);
        if (name.endsWith(".ttl")) doc.save(dir.resolve(name), RdfFormat.CANONICAL_TURTLE);
        else doc.save(dir.resolve(name));
    }
}
