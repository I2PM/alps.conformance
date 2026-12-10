# alps.conformance

A shared conformance suite for the PASS libraries ([alps.java.api](https://github.com/I2PM/alps.java.api),
[alps.python.api](https://github.com/I2PM/alps.python.api), and any later one, e.g. for TypeScript or Rust). It holds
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

For every editing scenario in `scenarios/` (steps as JSON), the statements the document must contain afterwards,
saved as stated and with links in both directions: `expected/scenarios/<name>.*.nt`.

[FORMAT.md](FORMAT.md) specifies every file exactly, and the operations of the scenarios, so that a library can be
checked without reading the reference's code.

The models: `models/basic/` (an order process, a broken variant, invalid IRIs in RDF/XML and JSON-LD, invalid
literals, and Example5 from the SimpleSim examples) and `models/sisi/` (22 small models for SiSi: sequences, choices,
loops, timeouts, communication, interface subjects, choice segments, extensions, guards, value stream and
categories).

## The reference

The expected results are written by `generator/Generate.java` with alps.java.api and alps-sisi:

```sh
java -cp "alps-java-api-1.1.1-all.jar;alps-sisi-0.1.0.jar" generator/Generate.java .
```

(separate the jars with `:` on Linux and macOS). It rewrites `expected/` completely. The current results come from
alps.java.api 1.1.1 and alps-sisi 0.1.0.

**Checking the Java library:** build it, run the generator with the new jars, and look at `git status`: no change
means it still conforms; a change is either a bug or an intended change, which then needs the same change in the
other libraries.

**Checking the Python library:** `tests/test_conformance.py` in alps.python.api runs every model and scenario (it
finds the suite next to the project or through `ALPS_CONFORMANCE`).

**Real models** that cannot be part of the suite: `Generate.java --models <folder> <out>` writes the reference's
results for any folder; alps.python.api's `tools/compare_with_java.py` uses that to compare.

## Adding to the suite

Add a model to `models/` or a scenario to `scenarios/`, run the generator, check the new expected files by eye, and
run every library's check. A library that differs from the reference has a bug, unless the reference has one: the
suite has already found one in each (alps.java.api 1.1.1 and alps.python.api 1.1.1).

## License

MIT, see [LICENSE](LICENSE). The ontologies the models refer to are the Standard PASS ontology and ALPS_ONT.
