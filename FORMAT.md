# Format of the expected results

All text files are UTF-8 with LF line endings and a final line break; an empty file means "nothing". IRIs are
written in full. Lists of elements are written `[iri1,iri2]`, without spaces, in the order the library returns them;
an absent value is `-`. Booleans are `true`/`false`. Kinds are the names of the libraries' enums (`FULLY_SPECIFIED`,
`SEND`, `BASE`, ...), which are the same in every language. A label is written after the IRI as ` "label"` (a space,
then the label in double quotes, line breaks replaced by spaces) and left out when the element has none; the label
is the one the libraries' `label` returns (English, else untagged, else any; from `hasModelComponentLabel`).

Elements are visited in the order the library's lists give them. In every library, a list of elements (the states of
a behavior, the outgoing transitions of a state, the subjects of a model, ...) is sorted by IRI, comparing UTF-16 code
units (Java's `String.compareTo`), and has no duplicates; where one element is asked for (a transition's source, a
behavior's initial state) and the document states several, it is the first of that order. The expected files check
this order.

## `expected/<model path>/` — one folder per file in `models/`

A file that cannot be read as an RDF document has only `reading.txt`, containing the single line `unreadable`.
Otherwise the folder holds the files below. Where a file holds several process models, each model's lines follow
one another (sorted by the model's IRI), and SiSi's tables are in `sisi-<model ID>/` instead of `sisi/` (an ID
reduced to `[A-Za-z0-9_-]`, other characters replaced by `_`).

### `load-issues.txt`

One line per load issue, in the order the library reports them:

    <KIND> <line> <occurrences> | <message>

`KIND` is `IRI_REPAIRED`, `IRI_INVALID` or `LITERAL_INVALID`; `line` is 0 when unknown. The message is the issue's
`message` (as in alps.java.api's `LoadIssue.message()`).

RDF/XML files are decoded as Java decodes them: a byte order mark, else the encoding of the XML declaration with
Java's charset (ISO-8859-1 maps every byte to the same code point; unassigned bytes of single-byte charsets such as
windows-1250 or windows-1252 become U+FFFD; UTF-16 without a byte order mark is big-endian), else UTF-8
(`models/basic/latin1-labels.owl`, `latin9-labels.owl`, `cp1250-labels.owl`). Turtle, N-Triples and JSON-LD are UTF-8.

Language tags are kept as Jena reads them: any tag, also one that is not well-formed BCP 47 (`x`, `en_US`, `123`),
in Jena's case (`EN-us` becomes `en-US`, `zh-hant-tw` `zh-Hant-TW`, `DE-A-XYZ` `de-a-xyz`); a document with such
tags is readable (`models/basic/language-tags.*`). Jena reads `--` in a tag as the start of an RDF 1.2 base
direction and refuses a document with another direction than `ltr` or `rtl`; the suite leaves that out.

The line of an invalid literal (`LITERAL_INVALID`) is the one Jena's parser names for the first literal with that
value: in Turtle where the literal starts, in RDF/XML where the element holding it is closed. N-Triples and JSON-LD
get no line from Jena: the first occurrence of the value as written in the original text, else 0
(`models/basic/literal-lines.*`).

A duration literal (`xsd:duration`, `xsd:dayTimeDuration`, `xsd:yearMonthDuration`) is valid when its text, without
spaces, tabs, line feeds and carriage returns at either end, has the XML Schema form (ASCII digits only) of its type and its years, months, days, hours and minutes are at
most 2,147,483,647 each, counted by value (`PT00000000002147483648H` is too large). The seconds have no limit. This is
Jena's decision, which alps.java.api follows also for the `xsd:duration` values Jena itself fails on
(`models/basic/duration-literals.ttl`).

### `reading.txt`

How the model reads through the typed views:

    model <iri>[ "label"]
      layer <iri> kind=<LayerKind> priority=<n|-> extends=[<layers>]
      subject <iri>[ "label"] kind=<SubjectKind> start=<bool> extends=<subject|-> max=<n|->
        behavior <iri> kind=<BehaviorKind> initial=<state|-> ends=[<states>]
          state <iri>[ "label"] kind=<StateKind> initial=<bool> end=<bool> out=[<transitions>]
          transition <iri> kind=<TransitionKind> alps=<AlpsType> source=<state|-> target=<state|->
              condition=<ConditionKind|-> message=<message|-> partner=<subject|-> timeout=<text|->

(the transition line is one line; it is wrapped here). Per model: its layers, then its subjects, each with its
behaviors, each with its states and then its transitions; then the model's message specifications
(`  message <iri>[ "label"]`) and message exchanges (`  exchange <iri> sender=<subject|-> receiver=<subject|->
message=<message|->`). Indentation: two spaces per level, as shown. `subjects`, `messages` and `exchanges` of a model
are all those it contains, directly or through layers.

### `snapshot.txt`

The model's snapshot (`model.snapshot()`):

    snapshot <model iri> size=<number of elements> start=[<subjects>]
      subject <iri> kind=<SubjectKind> base=<behavior|-> behaviors=[...] in=[<exchanges>] out=[<exchanges>] refs=<subject|->
        behavior <iri> initial=<state|-> ends=[<states>] states=<count> transitions=<count>
          state <iri> containing=<state|-> inner=[<states>] initialInner=<state|-> out=[<transitions>] in=[<transitions>]
          transition <iri> source=<state|-> target=<state|-> message=<message|-> partner=<subject|-> exchange=<exchange|-> duration=<d|->
            receives=[<transitions>]      (after a send transition: matching receives)
            sends=[<transitions>]         (after a receive transition: matching sends)

`duration` is the timeout as a duration read like Java's `Duration.parse` and written like Java's
`Duration.toString` (`PT2H30M`, `PT48H`, `PT1.5S`), or `-`. `Duration.parse` gives no duration when a number or a
step of its arithmetic leaves the range of a Java `long` of seconds: each part as written, each part in seconds, the
sums of minutes and seconds, of hours and that, of days and that, the seconds with a negative fraction, and the
negation of the whole (`models/basic/large-timeouts.ttl`).

### `validation.txt`

The findings of `validate()` with default options, in the libraries' order: errors first, then by rule, element IRI
and message (strings compare by UTF-16 code units, as Java's `String.compareTo`). Namespace and local name of an IRI
are split as Jena does (`Util.splitNamespaceXML`): the local name is the longest XML name at the end that starts with
a letter or `_`, so `...#1Subject` and `...#Fully%20Specified` are not in the Standard PASS namespace
(`models/basic/validation-ties.ttl`). An element counts as part of the document when it appears in its own
statements in any position (subject, predicate or object).

    <SEVERITY> <rule> <element iri> | <message>

### `sisi/subjects.csv`, `sisi/end-states.csv`, `sisi/findings.csv`

SiSi with default settings, as the reports `subjectsCsv`, `endStatesCsv` and `findingsCsv` write them
(semicolon-separated; times in hours with two decimals, chances with four; numbers formatted like Java's
`String.format(Locale.ROOT, "%.2f", x)`, which rounds the shortest decimal form of `x` half up).

`findings.csv` starts with the finding's section: `CONSTRUCTION`, `ADDITIONAL` or `RUNTIME_CHANCE`, the sections of
the Visio add-in's model check report. A finding's section is the phase of the run in which SiSi first found it:
setting up the subjects and their paths (construction), then the guard notes and the repeated calculation of the
communication (additional), then the final calculation of each subject's runtime (runtime chance). A finding found
again later keeps its first section and is listed once.

### `sisi/model-check.json`, `sisi/model-check-validated.json`

The model check (`ModelCheck.run(model)`): SiSi with the settings of the Visio add-in's Model Check button
(recursion depth 2, 1 sigma for min/max, absolute min/max, warning below 90%), reported as JSON. In
`model-check-validated.json` the ontology validation runs first (`withValidation()`); as `validation.txt` was made
from the same unchanged document before, the model check reuses that result (`"reused": true`). With validation
errors SiSi does not run (`"simulated": false`, no findings).

The JSON is written, not serialized, so that it is the same text in every library:

    {
      "model": "<model iri>",
      "depth": 2,
      "validation": null,
      "simulated": true,
      "counts": {"construction": 1, "additional": 0, "runtimeChance": 2},
      "advice": "<advice>",
      "findings": [
        {"section": "CONSTRUCTION", "severity": "WARNING", "subject": "<name>", "element": "<iri>", "message": "<message>"},
        {"section": "RUNTIME_CHANCE", ...}
      ]
    }

- Two spaces of indentation; one finding per line; an empty list is `[]`; the file ends with a newline.
- With validation, `"validation"` is one line opening the issue list, then one issue per line, then `  ]},`:
  `"validation": {"reused": true, "errors": 0, "warnings": 2, "issues": [` ... `{"severity": "WARNING", "rule":
  "<rule>", "check": "<CHECK>", "element": "<iri>", "message": "<message>"}` ... (or `"issues": []},` without issues).
- Strings are escaped as JavaScript's `JSON.stringify` does: `\"`, `\\`, `\b`, `\f`, `\n`, `\r`, `\t`, other
  characters below U+0020 as `\u00xx` (lowercase hex); everything else as it is (UTF-8).
- `advice` is the library's advice for what to do next; its wording is part of the format (see `ModelCheckReport.advice()`
  in alps.java.api).

## `scenarios/<name>.json` and `expected/scenarios/`

A scenario is a list of steps that edit a document. A library runs the steps in order and saves the document twice:
with links as stated and with links in both directions. The results must equal
`expected/scenarios/<name>.as-stated.nt` and `<name>.both-directions.nt` **as sets of statements** (compare parsed
graphs, not text: libraries may escape or order N-Triples differently). The expected files are sorted for
readability. Scenarios create no blank nodes.

Elements are named by their model component ID (`element_by_id`); every element a step creates gets the step's
`id`. Property and type IRIs may use the prefixes `pass:`, `alps:`, `xsd:`, `rdf:`, `rdfs:` and `owl:`; a
`file` is relative to the suite's folder. Kinds are enum names. A step without a `kind` uses the library's default.

| op | fields | does |
|---|---|---|
| `create_document` | `base` | starts a new, empty document |
| `load` | `file` | starts with a loaded document |
| `create_process_model` | `id` | |
| `create_layer` | `in` (model), `id`, `kind`? | default `STANDARD`; priority: the model's highest layer priority + 1, or 1 |
| `create_subject` | `in` (model or layer), `id`, `kind`? | default `FULLY_SPECIFIED` |
| `create_message_specification` | `in`, `id` | |
| `create_message_exchange` | `in`, `id`, `sender`, `receiver`, `message` | |
| `create_base_behavior` | `subject`, `id` | priority 1 |
| `create_behavior` | `subject`, `id`, `kind` | priority 1 |
| `create_state` | `behavior`, `id`, `kind` | |
| `create_transition` | `behavior`, `id`, `source`, `target`, `kind`? | without `kind`: from the source state |
| `set_priority` | `element` (layer, behavior or transition), `value` | |
| `set_start_subject` | `element`, `value` (bool) | |
| `set_maximum_instances` | `element`, `value` | |
| `set_extended_subject`, `set_referenced_subject` | `element`, `target` | |
| `set_initial_state`, `set_end_state` | `element`, `value` (bool) | |
| `set_source`, `set_target` | `element` (transition), `target` (state) | |
| `set_message` | `transition`, `partner`, `message` | |
| `set_timeout` | `transition`, `duration` (ISO 8601, e.g. `PT2H30M`) | |
| `set_sender`, `set_receiver`, `set_message_type` | `element` (exchange), `target` | |
| `set_id` | `element`, `value` | |
| `set_label` | `element`, `text`, `language`? | default `""` |
| `set_comment` | `element`, `text` | |
| `set_value` | `element`, `property`, `value`, `datatype`? | without `datatype`: a plain string |
| `add_related`, `remove_related` | `element`, `property`, `target` | |
| `add_type`, `remove_type` | `element`, `type` | |
| `delete` | `element` | with everything that goes with it |
