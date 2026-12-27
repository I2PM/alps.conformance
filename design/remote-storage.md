# Design: model storage beyond a local file

Status: **draft, reviewed 2026-12-18** (answers in section 8). Nothing here is implemented yet. It applies to all five PASS libraries
(Java as the reference, Python, TypeScript, C#, Rust), and the conformance suite will check every shared part.

## 1. What we want

1. **One program, any location.** A program opens a model from a file or from a server, works with it, and saves it
   back. Switching between the two changes one line, the location, and nothing else.
2. **Several people can work on one model**, without silently overwriting each other's work.
3. **Versions.** Every saved state can be found again, and important states can be named, such as "submitted" or
   "v2".
4. **Security.** Only the right people can read or change a model. Credentials never end up in model files or in
   code.
5. **Keep what works.** Loading, inference, validation, snapshots and SiSi stay as they are. They work on the whole
   model in memory, and models are small (tens to a few thousand statements).

Not a goal: querying or reasoning on the server, or loading only part of a model. Because models are small, loading
and saving the whole model is simpler and fast enough.

## 2. The options

| | A. Files + git | B. RDF triple store | C. Neo4j | D. Own model service (later) |
|---|---|---|---|---|
| Where the model lives | A file in a git repository (GitHub, GitLab, ...) | A named graph on a SPARQL server (Fuseki, Oxigraph, GraphDB, Stardog, ...) | Nodes and relationships in Neo4j | A small web service in front of B or A |
| The model's form | RDF, as now | RDF, as now | Converted to a property graph | RDF |
| Several editors | Branches and merges | The last save wins, unless we add a check | The last save wins | Safe: a save fails if someone else saved meanwhile |
| Versions | Full history and tags, free | Not standard: we build it | None | Built in |
| Access control | Per repository | Per server or dataset, per graph only in commercial stores | Only in the paid edition | Per model |
| Standard | Files, git | W3C (SPARQL 1.1 Graph Store Protocol) | No (Cypher plus a plugin) | W3C protocol plus standard HTTP version checks |
| Effort per library | Small | Small: a few dozen lines of HTTP | Large: a mapping of our own, five times | Clients as in B, plus one service |

### A. Local files and git

This is the cheapest option with the best version history. Git hosting brings logins, rights per repository,
reviews, history and tags. It needs two things the libraries don't have yet:

- **A merge-friendly file format.** RDF/XML (`.owl`) is a poor format for git: one small change can rewrite many
  lines, so merges conflict for no reason. We add a **canonical form**: Turtle with a fixed prefix block and exactly one
  statement per line, sorted. Each change is then one line added or removed, and an element's statements stay next to
  each other in the diff. All five libraries must write it byte for byte the same way, and the suite will check that.
  `.owl` stays available for the Visio add-in and other tools.
- **A merge that understands models.** A line merge can't see that two people chose different initial states, or that
  one deleted a state another one still links to. The libraries get a **three-way merge**. It starts from the common
  version and both changed versions, and combines the added and removed statements. Where both sides changed something
  that can only have one value (an element's label in one language, a behavior's initial state, a transition's target,
  ...), it reports a conflict instead of keeping both values. Then it validates the result. This uses the
  library's own knowledge of the ontologies, so every model gets it without configuration. A small command-line program
  makes it git's **merge driver**, so `git merge` and `git pull` use it.

What to keep in mind:

- **Merges on the website.** GitHub's and GitLab's merge buttons don't use custom merge drivers (a known limitation that
  I haven't rechecked myself). Branches with conflicts are merged locally, and a CI check validates every pull request.
- **Non-developers.** People who don't use git need a simple front end, for example "save and share" in the Visio
  add-in through the hosting site's web API.
- **Blank nodes.** Statements about unnamed nodes have no stable sort order. PASS models practically never contain
  them, since every element has an IRI. The canonical form gives any that do occur a stable name.

### B. RDF triple stores

Each model is one **named graph** on the server. The library loads the whole graph and saves the whole graph through
the **SPARQL 1.1 Graph Store Protocol**: an HTTP GET and PUT with Turtle or N-Triples. This has big advantages:

- The model stays RDF, so nothing is converted and nothing can be lost.
- It is the same protocol for every server, so the server is a choice of whoever hosts it, not of the library.
- The client is small and the same in all five languages: HTTP plus the parsers the libraries already have. In C#,
  dotNetRDF also runs on .NET Framework 4.8, so the Visio add-in can use it. In the browser, the server must allow
  cross-origin requests (CORS).

Good reference servers:

- **Apache Jena Fuseki**: free and on the same basis as the Java library. It has password login and HTTPS. Rights can
  be set per dataset, but per graph only for read-only data. A security fix in late 2026 has been reported, from a
  secondary source not yet confirmed, so use a current version.
- **Oxigraph**: free and very small, from the same family as the Rust library, but with no login of its own. It runs
  behind a web server such as nginx, which handles logins.
- **Commercial stores** have rights per named graph: Stardog, GraphDB, Virtuoso (the latter also open source).

What's missing:

- **Safe saving.** The protocol has no "only save if nobody else saved since I loaded" check (HTTP `If-Match`), and no
  server I know of offers one. We can store a version number for each model and check it, but a plain SPARQL server
  can't make check-and-save one indivisible step. Two people saving at the same moment can still overwrite each
  other. That's fine for single users or small teams who coordinate. For more, see D.
- **Versions** we have to build ourselves: a numbered history (as a change log, or as copies of the graph for named
  versions) in a metadata graph next to the model.

### C. Neo4j

I looked at Neo4j as the only remote storage and as an extra option. The result:

- **As the only storage: not viable.**
  - Neo4j stores property graphs, not RDF. Converting uses the *neosemantics* plugin, which is a Labs project without
    vendor support. It isn't available in Neo4j's cloud service (Aura), and its last release was in June 2025.
  - With its default settings the plugin loses data. It keeps only the last of several values (for example, of several
    labels) and drops language tags. These settings are fixed once data is loaded.
  - Writing our own conversion would amount to building a triple store on top of Neo4j, five times over, with no
    standard and no use of the existing RDF tools.
  - Rights management and several databases need the paid Enterprise edition, and Rust has only a community driver.
- **As an extra option: possible, but not worth it now.** It would be a sixth, non-standard storage path in every
  library. If someone wants to analyse models in Neo4j, an **export** is enough: the plugin can import our canonical
  Turtle. We can revisit this if a real user already runs Neo4j.

Amazon Neptune serves both RDF and Cypher, but needs a signature on every request (AWS SigV4). That is hard in a
browser or in the Visio add-in, and it is a cloud service with running costs.

### D. Own model service (later)

A small web service speaks the same protocol as B, so the libraries need no new client, and adds what plain
servers lack:

- safe saving with `If-Match`: a save fails with "412 Precondition Failed" if someone else saved first;
- logins through the university's or company's single sign-on (OIDC);
- rights per model;
- history and named versions;
- an audit log.

Behind it can be a triple store, or a git repository, which would join A and B: web editing and git history in one.
This is its own project. It is worth it once several groups share models.

## 3. Decisions proposed

1. **Neo4j: no storage option**, at most a later export.
2. **One API for every location** (section 4), with two built-in storages: **file**, as now plus a canonical form and
   a merge, and **Graph Store Protocol**. D comes later and needs no new client code.
3. **The canonical form and the merge come first.** They're useful on their own (git, reviews, diffs), they're the
   basis of the version identity (section 5), and they're easy to test in the conformance suite.
4. **A model's version identity is a hash of its canonical form** (SHA-256). It is the same in all five libraries, the
   same for a file and on a server, and it shows at once whether two copies are identical.

## 4. How it looks in a program (Java; the other languages follow their own conventions)

```java
PassDocument doc = PassDocument.open("order.ttl");      // the location is a text, e.g. from a configuration file
PassDocument doc = PassDocument.open("https://server/dataset/data?graph=...");      // the same for a model on a server

// ... read, edit, validate as now ...

doc.save();                      // back to where it came from; nothing to do without changes
                                 // ConcurrentChangeException if someone else saved meanwhile
PassMerge.Result r = doc.mergeWithStored();   // then: my changes + what is stored now
r.conflicts();                   // what both sides changed differently; empty if none
r.merged().save();

doc.saveAs(ModelLocation.file(Path.of("copy.ttl")));    // move to another place, e.g. from a server to a file
doc.contentHash();               // the version of the model's content, the same wherever it is stored
```

`ModelLocation` is an interface (name, format, read, write with an expected revision), so programs can add their own
kinds of storage. Each location says itself what identifies a stored state: for a file the SHA-256 of its bytes.

Credentials come from a provider (environment, a key store, or a login dialog in the add-in), never from the model.
The library sends them only over HTTPS, unless the server is on the same machine.

## 5. Versions and safe saving

- **Version identity:** the SHA-256 of the canonical form. A file in git and the same model on a server have the same
  version, and two libraries that read the same model compute the same version.
- **On a server (B):** next to each model, a metadata graph records the version, the time, who saved it (if the server
  tells us), and the previous version. A save first checks that the version on the server is still the one loaded.
  This check can't fully prevent two simultaneous saves (see B), which the service (D) will make safe.
- **Named versions:** in git, tags. On a server, a copy of the graph under a versioned name.
- **History:** in git, the commits. On a server, the metadata graph's chain of versions, and optionally the changes
  in Jena's RDF Patch format, which is simple and readable in every language.

## 6. Security, by option

- **Files and git:** rights per repository, given by the hosting site: logins, two-factor authentication, reviews,
  protected branches. Models for different groups go into different repositories.
- **Triple store:** always HTTPS. Logins by password, or better by token through a web server in front. Rights per
  dataset, so put models with different readers into different datasets. Rights per model only with commercial stores
  or with D.
- **Libraries:** never write credentials into a model or a log. Accept tokens from a provider. Refuse plain HTTP to
  other machines unless the program explicitly allows it.
- **At rest:** encryption by the server's disk or the hosting site. The libraries don't encrypt models themselves.

## 7. Plan

1. **Canonical form and version hash** in all five libraries, plus suite tests in which all five write byte-identical
   files and compute equal hashes. With it, a small **convert command** between all formats, including the canonical
   form (use cases 1–3). *Done 2026-12-19 (version 1.2.0):* FORMAT.md specifies it; Java, Python, TypeScript, C# and
   Rust write the same text for all 44 suite models and 30 real models; command line in Java, Python, TypeScript and
   Rust. Open: XML literals (`rdf:parseType="Literal"`) exactly as Jena reads and validates them in every library;
   the test model for that is `design/pending/xml-literals.owl`.
2. **Three-way merge** in all five libraries, plus a merge command usable as a git merge driver (one small program is
   enough, for example the Java CLI or the Rust binary, which needs no runtime). Suite tests: base, mine and theirs in,
   merged model and conflicts out. *Done 2026-12-20 (version 1.2.0):* FORMAT.md specifies it (conflicts `VALUE`,
   `DELETED`, `INVALID`); all five libraries give the same results on 8 merge cases; the `merge` command of Java,
   Python, TypeScript and Rust works as git's merge driver and gives byte-identical files.
3. **`ModelLocation` and `open`/`save`** with the file storage, so the API is in place. *Done 2026-12-22 (version
   1.2.0)*, with `mergeWithStored` for the case that someone else saved first.
4. **Graph Store Protocol client** with version check, tested against Fuseki and Oxigraph. *Done 2026-12-24 (version
   1.2.0):* `HttpLocation` with `Credentials` (user and password, or token) in all five libraries, tested with
   Oxigraph 0.5.14 and Fuseki 6.4.0 (in memory, and with its database and a login). What the real servers taught:
   - Neither sends an `ETag` or honours `If-Match`, so saving compares the content hash before writing; the moment
     between check and write stays open, as expected (section 2, B). With a server that sends an `ETag` (such as D) it
     is closed.
   - Fuseki's database and Oxigraph rewrite values (`007` to `7`; Oxigraph also `PT0H30M` to `PT30M` and
     `xsd:positiveInteger` to `xsd:integer`). After writing, the library reads the model back and accepts such changes.
   - Metadata graphs, history and named versions on a server (section 5) are not built: without a server that enforces
     them, other programs would bypass them. They belong to D.
   - Web pages from another address can save to Fuseki, but not to Oxigraph (its CORS answer does not allow `PUT`).
5. Later, its own project: **the model service (D)**.

Steps 1 and 2 are a self-contained first release (use cases 1–3). Steps 3 and 4 follow as the second (use cases 4–6).

## 8. Use cases and answers from the review (2026-12-18)

There is no particular group of users yet, so the design follows use cases:

| Use case | Example | Storage | Server running? |
|---|---|---|---|
| 1. One modeller, with history | A student's thesis model | File + git (GitHub) | No |
| 2. Teaching | A course hands out a model; students hand in their versions; CI validates each one | File + git, pull requests with a validation check | No (GitHub runs the checks) |
| 3. Two or three people on one model | Research partners model one process in parallel | File + git, branches and the model-aware merge | No |
| 4. Programs that read or write shared models | Text-to-PASS writes its results, SiSi analyses many models, an engine runs them | Triple store (B) | Yes, continuously |
| 5. A reference model collection | Published models others can browse and query with SPARQL | Triple store (B), read-only for the public | Yes, continuously |
| 6. A web modelling platform (long term) | An in-browser editor with live collaboration | The platform's own server, which uses a library to store models (B or D) | Yes, continuously |

**What "server" means.** A triple store such as Fuseki or Oxigraph is a server *program*. It has to run continuously on
a server *computer* that the users or programs can reach: a virtual machine from the university's IT, a machine of
the chair, or a rented cloud machine. For development and tests it can run on a laptop. The libraries are only its
clients, so nothing of ours is installed on the server. That changes only with the own model service (D), which would
be our software running there. Use cases 1–3 need no server at all, since GitHub or GitLab is enough. Single sign-on
matters only for D.

**Answers:**

1. **Users:** none in particular yet, perhaps students. So files + git come first (use cases 1–3), and the triple
   store client second (4–5).
2. **Server:** none needed for the first steps. For use cases 4–5, one triple store program (Fuseki or Oxigraph) on a
   machine that runs continuously. Single sign-on only with D.
3. **Format:** canonical Turtle for versioning and merging. Every library already reads and writes all four formats
   (RDF/XML, Turtle, JSON-LD, N-Triples), so converting is one load and one save, and Protégé also reads Turtle. The
   libraries add a small **convert command** (for example `alps convert model.ttl model.owl`), so nobody needs Protégé
   for it. Teaching the Visio add-in to import Turtle is a separate, later step.
4. **Visio add-in:** later. The standalone libraries come first.
5. **Live editing:** a long-term goal, but not the libraries' job. The architecture for it is a web platform with
   its own synchronization between its browser clients, which stores the models through the libraries in persistent
   storage (B or D). The libraries help by being reliable for that storage. Their change log (RDF Patch, section 5)
   can later serve such a platform too.

## Sources and how sure they are

From a research pass on 2026-12-18. Items marked *secondary* come only from third-party sources and should be checked
before relying on them.

- SPARQL 1.1 Graph Store Protocol, no conditional requests in 1.1 or the 1.2 draft: https://www.w3.org/TR/sparql11-http-rdf-update/
- Fuseki access control (per graph only for read-only data): https://jena.apache.org/documentation/fuseki2/fuseki-data-access-control
- Fuseki security issue reported 2026-11-23 (*secondary*): https://www.openwall.com/lists/oss-security/2026/11/23/37
- Oxigraph server without its own login: https://docs.rs/crate/oxigraph-cli/0.5.7/source/README.md
- Stardog named-graph security: https://docs.stardog.com/operating-stardog/security/named-graph-security
- Virtuoso graph security: https://docs.openlinksw.com/virtuoso/fn_rdf_graph_user_perms_set
- neosemantics status, not on Aura: https://neo4j.com/labs/neosemantics/ ; releases: https://github.com/neo4j-labs/neosemantics/releases ;
  defaults (multiple values, language tags): https://neo4j.com/labs/neosemantics/5.14/config/
- Neo4j drivers (Rust only from the community): https://neo4j.com/docs/bolt/current/neo4j-drivers/
- Neptune request signing: https://docs.aws.amazon.com/neptune/latest/userguide/iam-auth-connecting.html
- dotNetRDF on .NET Framework: https://www.nuget.org/packages/dotNetRdf
- RDF canonicalization (RDFC-1.0): https://www.w3.org/TR/rdf-canon/
- Git merge drivers: https://git-scm.com/docs/gitattributes
- Jena RDF Patch: https://jena.apache.org/documentation/rdf-patch/
- A recent paper on shape-aware three-way merge of RDF (*not checked in detail*): https://arxiv.org/abs/2611.34870
