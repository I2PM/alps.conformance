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

**Faulty elements.** Models with these mistakes are read, not refused, and the same way everywhere
(`models/basic/elements-with-two-types.ttl` and `several-values.ttl`); most of them are also validation findings.

- **Two unrelated types.** An element gets the view of its most specific type. If two of its types are unrelated, such as
  `DoState` and `SubjectBaseBehavior`, the first of this order wins, whatever the order of the statements: process
  model, model layer, subject, subject behavior, state, transition, transition condition, message exchange, message
  specification. Containers come before what they contain, so a model or a behavior does not lose its contents.
- **Several values** of a property read as one value (ID, comment, priority number, timeout, ...): only literals count,
  links and blank nodes are ignored. Of several literals the one with the smallest text wins (UTF-16 code units; so `"10"`
  comes before `"9"`, and an empty text before all others). Lists of values are sorted the same way. Labels have their
  own rule (above).
- **Numbers** (priority numbers, maximum instances, bounds of multi sends and receives): the text of that value,
  whatever its datatype, must be an optional `+` or `-` and digits `0`-`9`, with white space around it (what JavaScript's
  `trim` removes), and lie between -2,147,483,648 and 2,147,483,647. Anything else is no number (`-`), also `1.0`, `1e2`,
  `1_000` and other scripts' digits. The smallest text is chosen first: if it is no number, there is none, even if
  another value is one.
- **Ignored numbers are reported.** The validation has the rule `ignored-number` (WARNING, group `STRUCTURE`): an element has
  a value for one of these properties, but no number results. The properties are `hasPriorityNumber` of layers, behaviors
  and transitions, `hasMaximumSubjectInstanceRestriction` of subjects, and `hasMultiSendLowerBound`,
  `hasMultiSendUpperBound`, `hasMultiReceiveLowerBound` and `hasMultiReceiveUpperBound` of transition conditions, each on its
  own. `*` (with white space around it as above) means "unlimited", as the Visio stencils write it: for the maximum and the
  two upper bounds it is no finding, but no number either. The message is `<property> is ignored: <value> is not a whole
  number in the digits 0-9 that fits into 32 bits`; the value is the chosen text in double quotes, without any literal the
  smallest IRI in `<` and `>`, else `a blank node`.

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

### `canonical.ttl`, `content-hash.txt`

The document in the **canonical Turtle** form (`RdfFormat.CANONICAL_TURTLE` or the libraries' equivalent, with the
default save options) and its **content hash**, the lowercase hexadecimal SHA-256 of that file's bytes, on one line.
Unlike the other save checks, `canonical.ttl` is compared byte for byte: every library writes exactly this text. The
form is ordinary Turtle, so any RDF tool reads it; it is made for git: one statement per line, sorted, so that a
change to a model is a change of single lines, and merges rarely conflict for no reason.

**Statements.** Those that saving with the default options writes: the document's own statements plus the reverse
direction of links (see *scenarios* below). A file in this form that is loaded and saved again in this form is
unchanged.

**Terms**, written the same way in the sort key and in the file, except for prefixes:

- **IRIs**: `<...>`. Characters U+0000–U+0020 and `<`, `>`, `"`, `{`, `}`, `|`, `^`, `` ` ``, `\` are written as
  `\u` and four uppercase hexadecimal digits; all others as they are.
- **Literals**: `"..."`, then `@` and the language tag as the library reads it (Jena's case, e.g. `en-US`), or `^^`
  and the datatype IRI; a literal of type `xsd:string` has neither. In the text, `\b`, `\t`, `\n`, `\f`, `\r`, `"`
  and `\` are written `\b`, `\t`, `\n`, `\f`, `\r`, `\"`, `\\`; the other characters U+0000–U+001F and U+007F as
  `\u00` and two uppercase hexadecimal digits; all others as they are. The lexical form is never changed (`"01"`
  stays `"01"`, an invalid value stays as it is).
- In IRIs and literals, an unpaired UTF-16 surrogate (possible in text from JSON-LD) is written as U+FFFD.
- **Blank nodes**: `_:b` and a name computed from what the blank node describes, so that the same model always gets
  the same names, in every library. The canonical form requires the blank nodes to form trees: each blank node is the
  object of at most one statement, and no blank node can reach itself. All models seen so far meet this (their blank
  nodes are OWL restrictions, data ranges and lists); a document that does not is refused with an error. For such a
  document there is no `canonical.ttl`, and `content-hash.txt` holds the single line `refused`. The same holds for a
  document with a language tag that Turtle cannot write (one that does not match `[a-zA-Z]+(-[a-zA-Z0-9]+)*`, such as
  `en_US`, which RDF/XML allows): the canonical form is always Turtle that can be read back.
  1. The **content** `C(b)` of a blank node `b`, computed from the leaves up: write one line for each statement
     with subject `b`: the predicate term (`<...>`), a space, the object term, where an object that is a blank node `c` is
     written `_:` followed by `C(c)`, and a line feed. Sort the lines (UTF-16 code units), join them, and take the
     lowercase hexadecimal SHA-256 of the UTF-8 bytes.
  2. Names are given from the roots down: first to the blank nodes that are the object of no statement, then to
     the blank nodes whose subject (the one statement `s p b` with object `b`) is an IRI or an already named blank
     node, and so on. The **key** `K(b)` is `C(b)` for a blank node that is the object of no statement; otherwise the
     lowercase hexadecimal SHA-256 of the UTF-8 bytes of the subject term (an IRI as above, a blank node as `_:` and
     its name), a space, the predicate term, a space, and `C(b)`.
  3. The **name** is `b` followed by the first 16 characters of `K(b)`. Blank nodes with equal keys describe the same
     thing in the same place and are interchangeable: taken in any order, they get `_2`, `_3`, ... appended to the
     name from the second on. (Their descendants' keys contain these names, so they stay distinct.)

**Order.** Each statement has a sort key, its N-Triples line: subject, predicate and object terms as above with full
IRIs, separated by single spaces, followed by ` .`. The statements are sorted by this key (UTF-16 code units).

**Prefixes.** The file starts with these lines, in this order:

```
@prefix : <namespace of the process models> .
@prefix alps: <http://www.imi.kit.edu/abstract-pass-ont#> .
@prefix owl: <http://www.w3.org/2002/07/owl#> .
@prefix pass: <http://www.i2pm.net/standard-pass-ont#> .
@prefix rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#> .
@prefix rdfs: <http://www.w3.org/2000/01/rdf-schema#> .
@prefix xsd: <http://www.w3.org/2001/XMLSchema#> .
```

The first line is written only if the document has process models and all of them share one namespace: a process model's IRI
up to and including its last `#`, or, without `#`, its last `/` (without either, the model has no namespace and the
line is left out). An IRI is written with a prefix, `prefix:local`, if it starts with the prefix's namespace and the
rest matches `[A-Za-z_][A-Za-z0-9_-]*`; otherwise it is written in full. With several matching prefixes the longest
namespace wins; of equally long ones, the one written first. These rules apply to subjects, predicates, objects and datatypes; the predicate `rdf:type` is
written `a`.

**Layout.** After the prefix lines, the statements follow in their order, one per line: subject, predicate and
object separated by single spaces, followed by ` .`. A blank line comes before the first statement and before each
statement whose subject differs from the previous one. Lines end with a line feed (U+000A), the last one too. The
file is UTF-8 without a byte order mark.

### Saving in RDF/XML: characters XML does not allow

Saving in RDF/XML is refused (an error; nothing is written), as by Jena, if an IRI or a literal contains a character
that XML 1.0 does not allow: U+0000–U+0008, U+000B, U+000C, U+000E–U+001F, U+FFFE or U+FFFF (tab, line feed and
carriage return are allowed). `canonical-edge-cases.ttl` has such a literal. Saving in the other formats writes it.

## Limits

Models come from other people. A reader refuses a document that goes beyond these limits (`reading.txt` is
`unreadable`), before its RDF parser sees it. The limits are the same in every library, so a document is readable
everywhere or nowhere. `models/hostile/` has documents within and beyond each of them.

**Entities in RDF/XML.** The reader replaces entity references itself and gives the XML parser a document without a DTD.

- The DTD is the `<!DOCTYPE ...>` that follows only white space, a byte order mark, comments and processing
  instructions. Comments, processing instructions, quoted texts and the internal subset `[...]` inside it do not end
  it. A DTD that does not end makes the document unreadable. For line numbers, it is replaced by as many line feeds as
  it contains.
- Definitions are `<!ENTITY name "value">` (or with single quotes) in the DTD, outside its comments and processing
  instructions; the first one of a name counts. Definitions of `amp`, `lt`, `gt`, `quot` and `apos` are ignored, and so
  are all other declarations: external entities (`SYSTEM`, `PUBLIC`) and parameter entities (`%`). In a value, the
  character references of `%` and `&` (decimal and hexadecimal) are replaced when it is defined.
- References `&name;` are replaced in text and in tags, not in comments, processing instructions and CDATA sections,
  and not the five predefined ones and character references. In a tag, `"` and `'` of the value are written as `&#34;`
  and `&#39;`. A `&` without a name and `;` is left to the parser.
- Unreadable: a reference to an entity that is not defined this way (if there is a DTD), one that contains itself, a
  reference inside values that are nested more than 20 deep (`entities-20-levels.owl` is the deepest readable case),
  and entities that add too much. The lengths of all values put in place, each entity's own value worked out once, may
  add up to 10,000,000 UTF-16 code units, or ten times the document's length if that is more.

**Nesting.** Counted from the text, outside strings, comments, IRIs and CDATA sections: at most 100 open elements in
RDF/XML (after replacing the entities), 100 open brackets `[ ( {` and `<<` together in Turtle and N-Triples, and 60 open
objects and arrays in JSON-LD. Blank nodes may be nested deeper by statements (`blank-node-chain.nt`); reading and the
canonical form must not run out of stack for them. Saving never writes a document that is nested beyond these limits:
a library writes such blank nodes side by side, or refuses to save in that format.

**External contexts in JSON-LD.** `"@context": "address"` and `@import` are not loaded, and make the document unreadable,
unless the program explicitly allows it. No other part of a document makes a reader open an address either
(`owl:imports`, external DTDs and entities).

**SiSi.** All paths of a run together may have 200,000 steps (states as visited on one path, including those cut off by
the recursion depth; the setting `maxPathSteps`), counted in the order they are built. A path may have 500 steps,
including those of the states calling the macro it is in. A behavior that goes beyond is not simulated; the steps
counted so far stay counted, so with the total used up, neither are the behaviors after it. Its findings so far are
kept, one `ERROR` is added for the subject (see `paths-doubling.ttl` and `paths-long.ttl`), and its states are not
reported as unreachable.

**Formulas in CSV.** A text that starts with `=`, `+`, `-`, `@`, a tab or a carriage return gets an apostrophe in front
(before quoting), so a spreadsheet does not run it. A text with a carriage return is quoted as well.

## `merges/<name>/` and `expected/merges/<name>/` — three-way merge

A merge case is a folder with three documents: `base` (the common earlier version), `ours` and `theirs` (two edits of
it), each as `base.<ext>`, `ours.<ext>` and `theirs.<ext>` in any readable format; an empty file is an empty
document, without any statement (git's merge of a file added on both sides; a rule for merge inputs, as in the libraries' `merge` commands,
not for loading in general). The libraries merge them
(`PassMerge.threeWay(base, ours, theirs)` in Java) and must produce `expected/merges/<name>/merged.ttl` (the merged
document in canonical Turtle, byte for byte) and `conflicts.txt` (one line per conflict, sorted by UTF-16 code units;
empty without conflicts).

**Statements.** Each document is taken as the set of its canonical statements: the statements of its canonical
Turtle form (the default save statements, with links in both directions), each written as its sort key (the
N-Triples line with canonical blank node names, see `canonical.ttl`). A document the canonical form refuses cannot be
merged. Because blank node names come from their content, an unchanged OWL restriction has the same name in all three
documents, and a changed one is a removed and an added restriction.

**Result.** With `B`, `O`, `T` the statement sets of base, ours and theirs: the merged set is
`(B − ((B − O) ∪ (B − T))) ∪ (O − B) ∪ (T − B)`: what either side removed is removed, what either side added is added.
The merged document is the document of these statements (loaded as N-Triples, with ours' base IRI).

**Conflicts.** The merged document always exists; conflicts say where it needs a person's decision. Three kinds:

1. `VALUE`: both sides changed a value that can only have one, differently. Statements are grouped by **key**:
   subject, predicate and, for literals, the language tag (`""` without one). For a key, let `VB`, `VO`, `VT` be the
   sets of objects in `B`, `O` and `T`. A key is single-valued if its predicate is one of the properties the
   validation shapes allow at most once (`pass:hasModelComponentID`, `pass:hasPriorityNumber`,
   `pass:hasInitialState`, `pass:hasSourceState`, `pass:hasTargetState`, `pass:hasTransitionCondition`,
   `pass:hasMessageType`, `pass:hasSender`, `pass:hasReceiver`, `pass:containsPayloadDescription`,
   `pass:hasFunctionSpecification`, `pass:hasMaximumSubjectInstanceRestriction`, `pass:references`,
   `pass:referencesMacroBehavior`, `pass:requiresMessageSentFrom`, `pass:requiresMessageSentTo`,
   `pass:requiresPerformedMessageExchange`, `pass:requiresReceptionOfMessage`, `pass:requiresSendingOfMessage`,
   `alps:extends`), or if every object in `VB ∪ VO ∪ VT` is a literal (labels per language, comments, IDs, durations
   and other values). A single-valued key conflicts if `VO ≠ VB`, `VT ≠ VB` and `VO ≠ VT`. Line:
   `VALUE <subject> <predicate>` (then ` @` and the tag for a key with a language tag), then ` | base: `, the terms of
   `VB`, ` | ours: `, the terms of `VO`, ` | theirs: `, the terms of `VT`; each set's terms sorted (UTF-16 code units)
   and separated by single spaces, `-` for an empty set. Terms are written as in the sort keys.
2. `DELETED`: one side deleted an element the other side changed. An IRI `s` that is the subject of a statement in
   `B` is deleted on a side if that side has no statement with subject `s`; it is changed on the other side if that
   side added (has, but `B` has not) a statement with `s` as subject or object. Line:
   `DELETED <s> | deleted in ours, changed in theirs` (or `deleted in theirs, changed in ours`).
3. `INVALID`: the merge produced a validation error neither side had. A finding of severity `ERROR` in the merged
   document's validation (default options) is new if neither ours' nor theirs' validation has a finding with the same
   rule, element IRI and message. Line: `INVALID <rule> <element IRI> | <message>` (line breaks in the message
   replaced by spaces).

A case's `expected/merges/<name>/merged.ttl` is absent and `conflicts.txt` holds `refused` if a document is refused.

## `scenarios/<name>.json` and `expected/scenarios/`

A scenario is a list of steps that edit a document. A library runs the steps in order and saves the document twice:
with links as stated and with links in both directions. The results must equal
`expected/scenarios/<name>.as-stated.nt` and `<name>.both-directions.nt` **as sets of statements** (compare parsed
graphs, not text: libraries may escape or order N-Triples differently). The expected files are sorted for
readability. Scenarios create no blank nodes. The document in canonical Turtle must equal
`expected/scenarios/<name>.canonical.ttl` byte for byte (see `canonical.ttl` above).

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
