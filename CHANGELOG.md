# Changelog

## Unreleased

- New folder `verification/`: cases for the implementation check ("model Y implements model X"), with the expected results
  of the Java module alps-verification. Its format is in verification/README.md. The other libraries need not run it yet.
- Two new models: standard-pass-without-layers.ttl (a macro and a guard belonging to a subject directly)
  and extension-behaviors-listed-twice.ttl (behaviors listed in an extension and in the subject it extends belong to the
  extension).
- Two more models (85 in all) and their rules in FORMAT.md, "Faulty elements": elements-with-two-types.ttl (the container
  wins, e.g. a behavior that is also typed as a state stays a behavior) and several-values.ttl (only literals count, the
  smallest text wins, numbers are plain digits in the range of 32 bits).
- New validation rule `ignored-number` (FORMAT.md, "Faulty elements"): a warning for a value that should be a number but is
  read as none. Five models with an invalid value get it (invalid-literals.*, literal-lines.*).
- New verification cases behavior-rules/bounds-in-plain-digits-*: bounds in other digits than 0-9 are no bounds.
- New verification cases acme-travel/*: the travel agency of the DecSerFlow paper (van der Aalst and Pesic) as an abstract
  model, an agency that implements it, and 15 agencies that break one of its rules.
- sisi/an-extension-answers-for-its-base-subject.ttl no longer expects a false warning: its extension sends the message.
- The libraries bundle the ALPS ontology 0.9.1 now, and the validation message about unknown classes names it.

## 1.1.0 (2026-12-27)

For version 1.2.0 of the libraries. 81 models, 8 merge cases and 3 editing scenarios.

- The canonical Turtle form and its hash (FORMAT.md): every model's `canonical.ttl` and `content-hash.txt`, and each
  scenario's `<name>.canonical.ttl`, compared byte for byte. New models canonical-edge-cases.ttl and
  canonical-refused.ttl.
- The three-way merge (FORMAT.md): cases in `merges/` (base, ours, theirs) with `expected/merges/<name>/merged.ttl` and
  `conflicts.txt`. generator/MakeMergeCases.java writes the inputs.
- The expected files check the order of lists: elements are written in the order the library returns them, sorted by
  IRI (comparing UTF-16 code units).
- New layers and behaviors get priority numbers (FORMAT.md, `create_layer` and `create_behavior`); `set_priority` also
  applies to behaviors and transitions. The scenario build-order-process checks both.
- Limits for documents made to do harm (FORMAT.md, "Limits"): entities, nesting, external contexts, SiSi's path steps, and
  formulas in CSV files. New models in `models/hostile/`, written by generator/MakeHostileModels.java: files just within
  and just beyond each limit.
- design/remote-storage.md: how models are stored beyond a local file, and why.

## 1.0.0 (2026-12-16)

The first release, for alps.java.api and alps-sisi 1.1.1 and the libraries in Python, TypeScript, .NET and Rust of
the same version.

- 42 models (`models/basic`, `models/sisi`) and 3 editing scenarios, with the reference's results for reading, load
  issues, snapshots, validation, SiSi and the model check; FORMAT.md specifies every file.
- `generator/Generate.java` writes the expected results with the reference, also for any folder of real models
  (`--models`).
