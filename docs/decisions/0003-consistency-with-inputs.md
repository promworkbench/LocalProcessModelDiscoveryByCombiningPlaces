---
Status: Draft
Date: 2026-12-09
Authors: VikiPeeva
Reviewers: <!-- @handle, @handle -->
Replaces: –
Superseded by:
---

# ADR-0003: Consistency of Stored Results with Their Inputs

## Context

Stored results refer to the inputs they were computed from, which are stored in separate files:

- The local alignments ([ADR-0001](0001-lpm2log-storage-format.md)) refer to the events of an event log, to the LPMs of
  an LPM set and to the actions of these LPMs. XES events have no identifier, so an event is identified by its position
  (`t<i>-e<j>`, the j-th event of the i-th trace). LPMs and actions are identified by their IDs.
- An LPM set ([ADR-0002](0002-lpm-set-storage-format.md)) refers to the event log it was discovered from.

So far, these references are only names (`"eventlog": "name-id"`, `"lpm_set": "name-id"`). The inputs can change
independently of the results, and then the references silently point to something else:

- **The event log changes.** A trace is filtered out, the traces are sorted, or an event is removed. For example, if
  the first trace of a log is filtered out, the stored event `t1-e5` now refers to the fifth event of what was the
  second trace, and nothing detects it.
- **The LPM set is saved by another tool.** Other tools do not always keep the IDs of the model elements: ProM writes
  new IDs to PNML files, and PM4Py writes new UUIDs to PTML files (see the ID round trip in ADR-0002). The model is
  unchanged, but the stored action IDs no longer exist.
- **An LPM is changed.** Another tool adds or removes an arc. The stored alignments may still look valid, but they no
  longer belong to the model.

We need to decide what a stored result keeps about its inputs, and what a reader does when the inputs do not match.

## Decision Drivers

The choice affects (in order of importance):

- correctness: a result that no longer matches its inputs is detected, not silently used,
- robustness: saving an unchanged event log or LPM again, also with another tool, does not invalidate the results,
- interoperability: other tools can compute the same check from this document alone, in any language,
- cost: the storage and the time needed for the check,
- simplicity: the check is easy to implement and to explain.

## Options Considered

### Event Log

#### Option L1: Name Only

The event log is referenced by its name (the current state).

**Pros**

- Nothing to compute

**Cons**

- A changed event log is not detected, and the positions of the events silently point to other events
- A renamed but unchanged event log looks like a different one

#### Option L2: Hash of the File

The event log is referenced by its name and a hash (e.g., SHA-256) of its file.

**Pros**

- Standard and simple (e.g., `sha256sum`)
- Detects every change of the file

**Cons**

- Changes when the unchanged log is saved again by another tool (attribute order, whitespace, `.xes` vs `.xes.gz`),
  so the results are reported as stale without a reason
- Changes when attributes that the results do not depend on change (e.g., timestamps)

#### Option L3: Fingerprint of the Activity Sequences

The event log is referenced by its name, the classifier, the number of traces and events, and a hash of the activity
sequences of its traces.

**Pros**

- Detects exactly the changes that make the positions or the activities of the events wrong: traces or events added,
  removed or reordered, or an activity changed
- Independent of how the log is serialized, so another tool can save it again
- The counts give a readable error (e.g., "expected 13,087 traces, found 13,000")

**Cons**

- Own definition, which every tool has to implement exactly
- Needs one pass over the event log
- Does not detect changes of other attributes (intended, since the results do not depend on them)

#### Option L4: Fingerprint per Trace

As L3, but with one fingerprint per trace in addition to the fingerprint of the log.

**Pros**

- A changed log makes only the results of the changed traces stale, which would support UC-W3 of the
  [use cases](../use-cases/local-alignment-storage.md#use-cases)

**Cons**

- 8–32 bytes per trace, i.e., several MB for millions of traces
- Traces are also identified by their position, so a removed trace still shifts all following traces

#### Option L5: Fingerprint of the Log Content

As L3, but the hash covers all attributes of the traces and events, not only the activities. The attributes are brought
into a normal form first, so that neither their order nor their notation in the file matters:

- the attributes of a trace or event are sorted by key, each written as its key, type and value; nested attributes are
  written the same way,
- values are written in one fixed notation per type, e.g., timestamps in UTC with milliseconds
  (`2026-12-09T10:00:00+01:00` and `2026-12-09T09:00:00.000Z` are the same), and floats without trailing zeros (`1.50`
  and `1.5` are the same).

The order of the traces and events still counts, since the events are identified by their position.

**Pros**

- Detects changes of all attributes of the traces and events, e.g., timestamps or resources, which matters for results
  that depend on them
- Independent of the order and notation of the attributes, whitespace and compression, unlike L2

**Cons**

- Reports results as stale when an attribute changes that they do not depend on, e.g., when a trace attribute is added
- Another tool may change more than the notation when it saves the log, e.g., drop nested attributes, cut the precision
  of timestamps, or turn integers into floats; the results are then stale although the activities are unchanged
- The largest own definition: every tool has to implement the normal form of every attribute type exactly
- Needs one pass over the event log with all attributes, including sorting and formatting them

**Alternatives**

- Cover only the attributes that the result depends on, and store their keys next to the classifier. This avoids most
  false reports, but every result has to declare its attributes.

### LPMs and Actions

#### Option M1: IDs Only

The LPMs and their actions are referenced by their IDs (the current state).

**Pros**

- Nothing to compute, direct lookup

**Cons**

- When another tool writes the LPM again with new IDs, the stored actions no longer exist
- A changed LPM is not detected

#### Option M2: Labels Instead of IDs

The actions are referenced by their labels instead of their IDs.

**Pros**

- Independent of the IDs, so other tools can write the LPMs again

**Cons**

- Ambiguous when several actions of an LPM have the same label. ADR-0001 explicitly allows this, and then which of them
  an event was matched to is lost
- Works only if an event is always matched to an action with the same label
- A changed LPM is not detected

#### Option M3: IDs, Labels and a Fingerprint of the LPM

The actions are referenced by their IDs. For each aligned LPM, the result also stores the labels of its actions and a
fingerprint of its structure without IDs (see [LPM Fingerprint](#lpm-fingerprint)). When the IDs do not match, they are
remapped in memory.

**Pros**

- Direct lookup by ID as long as the IDs are kept, which is always the case with our own reader and writer
- Rewritten IDs are remapped, also for actions with the same label (by replaying the stored occurrences)
- A changed LPM is detected

**Cons**

- Own fingerprint definition, which every tool has to implement exactly
- The remapping needs a replay when an LPM has actions with the same label
- The fingerprint describes the LPM only up to its labels (see [Consequences](#consequences))

**Alternatives**

- Write the remapped IDs back into the LPM set, so that the remapping is needed only once.
- Store the whole structure of the LPM instead of a fingerprint, which allows an exact comparison but is larger.

## Analysis

| Driver           | L1 | L2                       | L3                      | L4                  | L5                            | M1 | M2             | M3                            |
|------------------|----|--------------------------|-------------------------|---------------------|-------------------------------|----|----------------|-------------------------------|
| Correctness      | ✗ | ✓                       | ✓                      | ✓                  | ✓                            | ✗ | ✗ changed LPM | ✓                            |
| Robustness       | ✓ | ✗ any new serialization | ✓                      | ✓                  | ~ unrelated attribute changes | ✗ | ✓             | ✓                            |
| Interoperability | ✓ | ✓                       | ~ own definition        | ~ own definition    | ~ largest own definition      | ✓ | ✓             | ~ own definition              |
| Cost             | ✓ | ~ one pass over the file | ~ one pass over the log | ~ as L3, MB per log | ~ one pass, all attributes    | ✓ | ✓             | ~ replay for duplicate labels |
| Simplicity       | ✓ | ✓                       | ~                       | ✗                  | ✗                            | ✓ | ✓             | ~                             |

- **L1 and M1** fail correctness.
- **L2** detects too much: every result becomes stale when the log is only saved again.
- **L4** gives a finer result than L3, but only for changed traces; a removed trace still shifts all following ones.
  It is deferred (see [Unresolved Questions](#unresolved-questions)).
- **L5** also covers the other attributes, but the alignments depend only on the positions and activities of the events,
  so for them it only adds false reports compared to L3. It becomes relevant for results that use other attributes,
  e.g., timestamps.
- **M2** fails correctness like M1: a changed LPM is not detected as long as the labels stay the same. In addition, it
  loses which of several actions with the same label was matched, which is why ADR-0001 uses IDs.
- **M3** alternatives:
    - Writing the IDs back would change an LPM set by reading it, although the set may have been written by another
      tool, or may be read-only or shared.
    - Storing the whole structure is larger, and a fingerprint is enough to detect a change.

## Decision

<!-- Leave blank while Status is Draft or In Review.
     State what was decided and, critically, why this option over the others.
     Reference the decision drivers above. -->

> **Preliminary:** L3 for the event log and M3 for the LPMs and actions: they detect every change that makes a
> result wrong, and do not invalidate it when an input is only saved again.

### Metadata

A stored result keeps the following metadata about its inputs:

- `eventlog`: the event log
    - `name`: its file name,
    - `classifier`: the attribute keys that give the activity of an event (e.g., `["concept:name"]`),
    - `traces`, `events`: the number of traces and events,
    - `fingerprint`: the [event log fingerprint](#event-log-fingerprint).
- `lpm_set`: the LPM set
    - `id`: the ID of the LPM set,
    - `name`: its name or file name.
- `lpms`: one entry per LPM the result refers to
    - `id`: the ID of the LPM,
    - `fingerprint`: the [LPM fingerprint](#lpm-fingerprint),
    - `actions`: the actions of the LPM, each with its ID and label.

The alignments of ADR-0001 keep all three entries (see its Decision for where each format stores them). The discovery
metadata of an LPM set in ADR-0002 can keep `eventlog`.

Example, as in format C of ADR-0001, for the example log and `lpm1` of ADR-0001:

```json
"meta": {
  "eventlog": {
    "name": "log.xes",
    "classifier": [
      "concept:name"
    ],
    "traces": 2,
    "events": 8,
    "fingerprint": "sha256:4be1..."
  },
  "lpm_set": {
    "id": "0b7d...31aa",
    "name": "lpms.zip"
  },
  "lpms": [
    {
      "id": "lpm1",
      "fingerprint": "sha256:91c2...",
      "actions": {
        "t_a": "a",
        "t_d": "d"
      }
    }
  ],
  "variant": [
    "gapped-2",
    "local-4"
  ]
}
```

In formats D and E of ADR-0001, `lpms` is stored in two tables:

```sql
CREATE TABLE lpms
(
    lpm_id      TEXT PRIMARY KEY,
    fingerprint TEXT
);

CREATE TABLE actions
(
    lpm_id    TEXT,
    action_id TEXT,
    label     TEXT,
    PRIMARY KEY (lpm_id, action_id)
);
```

### Fingerprints

Both fingerprints are built as a string, encoded in UTF-8 and hashed with SHA-256. They are written as `sha256:`
followed by the hash in lowercase hexadecimal.

The string uses the four ASCII separator characters, written below as ␟ (U+001F), ␝ (U+001D), ␞ (U+001E) and
␜ (U+001C). Every item is **followed** by its separator (not joined by it), so that an empty list and a list with one
empty value give different strings. Activities and labels must not contain these characters; a writer refuses such
inputs. Sorting is by the UTF-8 bytes.

#### Event Log Fingerprint

- An event is written as the values of the classifier keys, each followed by ␝ (a missing value as the empty string),
  followed by ␟.
- A trace is written as its events, in event order, followed by ␞.
- The log is written as its traces, in trace order.

Example: the example log of ADR-0001 (traces `a b a c d` and `a x d`, classifier `["concept:name"]`):

```
a␝␟b␝␟a␝␟c␝␟d␝␟␞a␝␟x␝␟d␝␟␞
```

#### LPM Fingerprint

For an LPM that is a Petri net, the string consists of three parts. Numbers are written as decimal numbers.

1. **Transitions:** the labels of the transitions (a silent transition as the empty string), sorted, each followed by ␟.
   The part ends with ␜.
2. **Places:** each place is written as three fields, each followed by ␝, and then ␞:
    - the sorted labels of its input transitions, each followed by ␟,
    - the sorted labels of its output transitions, each followed by ␟,
    - its tokens in the initial marking.

   The places are sorted, and the part ends with ␜. The distinct place strings are numbered 1, 2, 3, ... in this order,
   so places with the same string share a number (e.g., 1, 1, 2), since their order is arbitrary.
3. **Final markings:** for each place with tokens in the marking, the number of the place and its tokens, each followed
   by ␝, and then ␞. These entries are sorted within a marking, and each marking ends with ␜. The markings are sorted
   as well. A net without final markings is treated as having one empty final marking.

The fingerprint describes the net as it is stored in the LPM set, not a tool's internal representation of it, which may
leave out or merge elements.

Example: `lpm1` of ADR-0001 (a → d: one place from `a` to `d`, no tokens, one empty final marking):

```
a␟d␟␜a␟␝d␟␝0␝␞␜␜
```

| Piece  | Meaning                                       |
|--------|-----------------------------------------------|
| `a␟d␟` | the transitions `a` and `d`                   |
| `␜`    | end of the transitions                        |
| `a␟␝`  | place 1: its input transitions                |
| `d␟␝`  | place 1: its output transitions               |
| `0␝`   | place 1: its tokens in the initial marking    |
| `␞`    | end of place 1                                |
| `␜`    | end of the places                             |
| `␜`    | end of the only final marking, which is empty |

If the final marking had one token in the place, the string would end with `␜1␝1␝␞␜` (place 1 has 1 token) instead of
`␜␜`.

For other modelling languages, the fingerprint is defined when they are supported.

### Check

When a stored result is read together with its inputs, the reader compares them with the metadata:

- **Event log:** if the counts or the fingerprint differ, the whole result is reported as stale. The events cannot be
  remapped, since they are identified only by their position.
- **LPM:** if an LPM is missing from the LPM set, or its fingerprint differs, the results of that LPM are reported as
  stale.
- **Actions:** if the fingerprint of an LPM is equal, but the IDs of its actions differ from `actions`, the stored IDs
  are remapped in memory: by label, and for actions with the same label, by the mapping under which all stored
  occurrences of the LPM can be replayed on the model. If several mappings fit, any of them gives valid results; if
  none fits, the results of the LPM are reported as stale.

The check changes neither the stored result nor its inputs.

## Consequences

**Positive**

- A result that no longer matches its event log or LPM set is detected instead of silently used.
- Results stay usable when another tool saves the event log or the LPMs again, also with new IDs.
- The event log reference is the same in ADR-0001 and ADR-0002, so it can be checked that an LPM set and its
  alignments come from the same event log.

**Negative / Trade-offs**

- The fingerprints are our own definition, so every reader and writer, also in other languages, has to implement them
  exactly; this needs tests with fixed expected hashes.
- Checking the event log needs one pass over it; the remapping needs a replay when an LPM has actions with the same
  label.
- The LPM fingerprint describes a Petri net only up to its labels: two different nets whose places have the same labels
  and tokens have the same fingerprint.
- A changed event log makes the whole result stale, also when only one trace changed.

**Follow-up actions**

- [ ] Implement both fingerprints, with test vectors (input and expected hash) that other implementations can use.
    - In our code, the LPM fingerprint has to be computed from the `AcceptingPetriNet`, since `LocalProcessModel` has no
      final markings and merges transitions with the same label
- [ ] Add the metadata to the readers and writers of ADR-0001
- [ ] Use `eventlog` for the event log in the discovery metadata of ADR-0002
- [ ] Implement the check and the remapping in the reader

## References

- [FIPS 180-4: Secure Hash Standard (SHA-256)](https://csrc.nist.gov/pubs/fips/180-4/upd1/final)
- [RFC 8785: JSON Canonicalization Scheme](https://www.rfc-editor.org/rfc/rfc8785) (considered for the LPM
  fingerprint; the separator strings were chosen instead, since they need no library and match the event log
  fingerprint)

### Prior Art

<!-- References to how others dealt with similar problems. In this section, you might reference standards from which 
you could draw inspiration.-->

- Git identifies its objects by a hash of their content instead of their name, so that the same content always has the
  same identifier.

## Unresolved Questions

- Should the event log fingerprint also be stored per trace (L4)? Then a changed log makes only the results of the
  changed traces stale, which would support UC-W3.
- How is a stale result reported to an analysis: as an error, as a flag per LPM, or by leaving the stale LPMs out?
