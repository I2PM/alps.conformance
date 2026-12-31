# alps.conformance

A shared conformance suite for the PASS libraries: [alps.java.api](https://github.com/I2PM/alps.java.api) (the
reference), [alps.python.api](https://github.com/I2PM/alps.python.api),
[alps.typescript.api](https://github.com/I2PM/alps.typescript.api),
[alps.net.api](https://github.com/I2PM/alps.net.api) (.NET; folder `v2`) and
[alps.rust.api](https://github.com/I2PM/alps.rust.api). Version 1.1.0, matching the libraries' 1.2.0. It holds
test models, editing scenarios, and what the reference gives for them. A library conforms when it gives exactly the
same results, so a model reads, validates and simulates the same in every language.

## What it checks

For every file in `models/`, the expected results in `expected/<path of the model>/`:

| File | What |
|---|---|
| `reading.txt` | How the model reads through the typed views: kinds, initial and end states, transitions with their source, target, message, partner and timeout, messages and message exchanges (or `unreadable`) |
| `load-issues.txt` | Repaired or invalid IRIs and invalid literals, with line, count and message |
| `snapshot.txt` | The model's snapshot: links, nesting, timeouts as durations, matching sends and receives |
| `validation.txt` | Every validation finding: severity, rule, element and message |
| `sisi/*.csv` | SiSi's tables: times, chances and costs per subject, end-state chances, model-check findings |
| `sisi/model-check*.json` | The model check's report, without and with the validation first |
| `canonical.ttl`, `content-hash.txt` | The model in canonical Turtle, byte for byte, and its SHA-256 (or `refused`) |

For every merge case in `merges/` (a base and two edits of it, `ours` and `theirs`), the merged model in canonical
Turtle and the conflicts: `expected/merges/<name>/merged.ttl` and `conflicts.txt`.

For every editing scenario in `scenarios/` (steps as JSON), the statements the document must contain afterwards,
saved as stated and with links in both directions: `expected/scenarios/<name>.*.nt`, and the result in canonical
Turtle: `<name>.canonical.ttl`.

The folder [verification](verification/README.md) is separate: cases for checking whether one model keeps the rules of
the abstract model it implements. All five libraries can do that; Java is the
reference, with its module alps-verification.

[FORMAT.md](FORMAT.md) specifies every file exactly, and the operations of the scenarios, so that a library can be
checked without reading the reference's code.

The models: `models/basic/` (an order process, a broken variant, Example5 from the SimpleSim examples, and the
corners where libraries went wrong: invalid IRIs in RDF/XML and JSON-LD, invalid literals and their lines, duration
literals and timeouts at Java's limits, encodings, JSON-LD named graphs, ties in validation and Jena's namespace
split, the canonical Turtle form, elements with two unrelated types or several values) and `models/sisi/` (22 small models for SiSi: sequences, choices,
loops, timeouts, communication, interface subjects, choice segments, extensions, guards, value stream and
categories), and `models/hostile/` (37 files made to use up memory, crash a parser or contact another computer, and
files that just stay within the limits).

## The reference

The expected results are written by `generator/Generate.java` with alps.java.api and alps-sisi:

```sh
java -cp "alps-java-api-1.2.0-all.jar;alps-sisi-1.2.0.jar" generator/Generate.java .
```

(separate the jars with `:` on Linux and macOS). It rewrites `expected/` completely. The current results come from
alps.java.api 1.2.0 and alps-sisi 1.2.0.

**Checking the Java library:** build it, run the generator with the new jars, and look at `git status`: no change
means it still conforms; a change is either a bug or an intended change, which then needs the same change in the
other libraries.

**Checking the other libraries:** each runs every model and scenario in its own tests and CI (it finds the suite
next to the project, or through an environment variable described in its README).

**Real models** that cannot be part of the suite: `Generate.java --models <folder> <out>` writes the reference's
results for any folder; alps.python.api's `tools/compare_with_java.py` uses that to compare.

## Adding to the suite

Add a model to `models/` or a scenario to `scenarios/`, run the generator, check the new expected files by eye, and
run every library's check. A library that differs from the reference has a bug, unless the reference has one: the
suite has found bugs in every library, the reference included (see the libraries' changelogs).

## License

MIT, see [LICENSE](LICENSE). The ontologies the models refer to are the Standard PASS ontology and ALPS_ONT.
