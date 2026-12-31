# Does a model keep the rules of its specification?

Test cases for the implementation check ("model Y implements model X"). Java is the reference:
[alps-verification](https://github.com/I2PM/alps.java.api/tree/master/verification). A library in another language, or
the VBA code of the Visio stencils, passes if it gives the same results for these cases.

Every case is a folder `cases/<group>/<name>-<number>/`:

| File | Content |
|---|---|
| `case.txt` | what to check and how |
| `specification.ttl` | the specification X; several of them are `specification-1.ttl`, `specification-2.ttl`, ... |
| `implementation.ttl` | the implementing model Y |
| `expected.txt` | what every library must find |
| `report.txt` | the report of the Java library, with messages and example runs |

All text files are UTF-8 with LF line endings. The models are Turtle and use only prefixes, `a`, `,`, `;` and `.`,
strings, numbers, booleans and comments. Most models start with a comment that says the same in short:

- `# Rules: A std:t1 B; A trigger:t2 C`: in X, the transition t1 leads from A to B, and so on. The kinds are `std`
  (standard), `trigger`, `prec` (precedence), `final`, `advice`, `restrict` (flow restrictor) and `restrict2` (in both
  directions). `{A,B}` is a group of states.
- `# Behavior: S>A A-t1>B B>E`: in Y, S leads to A, and A leads to B by a transition that implements t1. S is the start,
  E the end. The state A, or A2, implements the state A of X; `A_B` implements both. States named D implement nothing.

The comments are for people only. Some cases say more in the Turtle text than in the comment.

## case.txt

One entry per line, the parts separated by one space:

```
test BehaviorRulesTest.examples
mode open-world
specification specification.ttl http://example.org/x#X
implementation implementation.ttl http://example.org/y#Y
```

- `test`: where the case comes from in the Java module; to be ignored by a test program.
- `mode`: `open-world` or `strict`.
- `specification`, `implementation`: the file and the IRI of the process model in it. A file can hold more than one model.
- `without-layer`: the IRI of an extension layer that is left out (any number of lines).

## expected.txt

```
report http://example.org/x#X http://example.org/y#Y
result not-valid
finding error B4 http://example.org/x#A http://example.org/y#A
finding note C2 http://example.org/x#PB -
```

- `report`: a pair of specification and implementing model; what follows belongs to it. With several specifications there is one
  report for each, in the order of `case.txt`, and then one for each specification that implements another one of them.
- `result`: `valid`, `not-valid` or `not-fully-checked`.
- `finding`: severity (`error`, `specification-error`, `not-checked`, `warning`, `note`), rule, element of X, element of Y;
  `-` if there is none. The lines are sorted by their characters, and equal ones are written once.

A new implementation can be built in steps: first compare only the `result` lines, then the errors, then all findings.

`report.txt` shows how a finding reads. Messages should be the same in every library, but an example run may be another one
that shows the same mistake.

## Where the cases come from

They are the tests of the Java module, written to files. **Do not edit them here.** Change or add the test in
`alps.java.api/verification`, then replace the folder `cases` (in `alps.java.api/verification`):

```sh
rm -r ../../alps.conformance/verification/cases
../mvnw test -Dalps.conformance.export=../../alps.conformance/verification/cases
```

Tests with random models contribute their first 25 cases only.
