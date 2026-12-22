# Changelog

## Unreleased

- New: merge cases in `merges/` (base, ours, theirs) with `expected/merges/<name>/merged.ttl` and `conflicts.txt`;
  the rules of the three-way merge are in FORMAT.md. generator/MakeMergeCases.java writes the inputs.
- New: every model's `canonical.ttl` and `content-hash.txt`, and each scenario's `<name>.canonical.ttl`: the
  canonical Turtle form, compared byte for byte, and its SHA-256 (FORMAT.md). New models canonical-edge-cases.ttl
  and canonical-refused.ttl.
- The expected files check the order of lists: lists of elements are written in the order the library returns them,
  which FORMAT.md now specifies (sorted by IRI, comparing UTF-16 code units, in every library). alps.java.api used to
  return them in Jena's storage order.
- New layers and behaviors get priority numbers (FORMAT.md, `create_layer` and `create_behavior`); `set_priority` also
  applies to behaviors and transitions. The scenario build-order-process checks both.

## 1.0.0 (2026-12-16)

The first release, for alps.java.api and alps-sisi 1.1.1 and the libraries in Python, TypeScript, .NET and Rust of
the same version.

- 42 models (`models/basic`, `models/sisi`) and 3 editing scenarios, with the reference's results for reading, load
  issues, snapshots, validation, SiSi and the model check; FORMAT.md specifies every file.
- `generator/Generate.java` writes the expected results with the reference, also for any folder of real models
  (`--models`).
