---
Status: In Review
Date: 2026-04-17  
Authors: VikiPeeva
Reviewers: aarkue
Replaces:  
Superseded by:
---

# ADR-0001: LPM Set - Log Alignment Data Storage Format

## Context

We need to store _Local Process Models (LPMs) and their occurrence lists in an event log_. Event log sizes can vary,
but from the standard ones used for research in process mining, they go up to 1 GB. LPMs are usually small models
covering on average up to five activities, but for a single event log tens of thousands can be discovered. 
Moreover, LPMs can come with additional attributes about them, either computed from the occurrence lists or maybe 
manual annotations.

If one wants to be future-proof, a pessimistic estimation for size could be event logs processed by Celonis 
(from a couple of hundreds GB to TB of data).

#### Input

- Event log `log.xes` (XES format)
- LPM set (ZIP of PNML files)

For now, we make an assumption that the event log is an XES file and the set of LPMs is in a zip, where each individual
LPM is in a PNML format (the format can also be any of the other process model formats: BPMN, process tree, etc.).

XES events have no unique identifier, so in this document an event is identified by its trace and position:
`t<i>-e<j>` is the j-th event (1-based) of the i-th trace. LPMs are identified by their file name in `lpms/` without
the extension.

An event that is part of an occurrence is matched to an _action_ of the LPM: the element of the LPM that can be matched
to an event, independent of the modelling language (a visible transition in a Petri net, a leaf in a process tree, a
task in BPMN). Since several actions of an LPM may have the same label, an action is identified by its id within the
LPM, not by its label. In the examples below, the LPMs are Petri nets and `t_x` is the id of a transition.

The directory tree of the input files is as follows:

```ascii
├── lpms.zip
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
└── log.xes
```

## Decision Drivers

The choice affects:
- portability,
- storage efficiency,
- long-term maintenance cost,
- operational complexity,
- query performance (future),
- streaming (future).

Expected access patterns for the data currently are:
- Complete read/write
- Streamed read/write
- Random access read/write
- Query-based read/write

The concrete use cases the options are evaluated against are described in
[Local Alignment Storage: Use Cases](../use-cases/local-alignment-storage.md).

There also exist various ways one can align LPMs to an event log:

- The occurrence must occur within a locality window
- Aligned events must be adjacent
- One event can be used in multiple alignments
- etc.

Taking these variations into consideration, we have two options regarding the storage:
- The storage focuses on one variation
- The storage includes occurrence lists for multiple (or all possible) variations

We choose the first: one storage holds the alignments of exactly one variation, which is recorded in its metadata.
Alignments of different variations are kept in separate storages.

## Options Considered

### Option A: ZIP of models and XES

The occurrence list is stored directly in the event log such that for each event in the XES there is an attribute
`covering-lpms` where all LPM ids of the LPMs covering the event are listed. We use the file name of each LPM as the id to denote it in the list.

#### Output

```ascii
result/
├── lpms/
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
└── aligned_log.xes
```

The aligned event log `aligned_log.xes` is stored in the traditional XES format, but each event has an additional
attribute `covering-lpms` that lists all LPMs covering the event.

For each lpm, the concrete occurrence lists need to be reconstructed from the covered events.

#### Example:

**Input:**

$L = \langle a, b, a, c, d\rangle, \langle a, x, d\rangle$

$lpm1$: a -> d

$lpm2$: a -> b -> d

**Output:** The aligned event log is stored in the traditional XES format, but each event has an additional attribute
`covering-lpms` that lists all LPMs covering the event.

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<log xes.version="1.0" xes.features="nested-attributes" openxes.version="1.0RC7">
	<trace>
		<event>
			<string key="concept:name" value="a"/>
			<list key="covering-lpms" value="[lpm1, lpm2]"/>
		</event>
		<event>
			<string key="concept:name" value="b"/>
			<list key="covering-lpms" value="[lpm2]"/>
		</event>
        <event>
            <string key="concept:name" value="a"/>
            <list key="covering-lpms" value="[lpm1]"/>
        </event>
		<event>
			<string key="concept:name" value="c"/>
			<list key="covering-lpms" value="[]"/>
		</event>
		<event>
			<string key="concept:name" value="d"/>
			<list key="covering-lpms" value="[lpm1, lpm2]"/>
		</event>
	</trace>
	<trace>
		<event>
			<string key="concept:name" value="a"/>
			<list key="covering-lpms" value="[lpm1]"/>
		</event>
		<event>
			<string key="concept:name" value="d"/>
			<list key="covering-lpms" value="[lpm1]"/>
		</event>
	</trace>
</log>

```


**Pros**
- Using only existing formats

**Cons**

- Complete occurrence lists need to be reconstructed from the language of the model.
  > Consider the sequence model $a \rightarrow b$ and the log $L = [\langle e1:a, e2:a, e3:b \rangle]$. Each event
  > will be covered by the model, but if one wants to reconstruct the occurrence list, one should get $[\langle
  > e1:a, e3:b \rangle, \langle e2:a, e3:b \rangle]$ and cannot simply just take all events covered by the model.
  > The only way to do this would be to do a lookup at the model's language or do a replay on the model, both of which
  > are not cheap operations.
- Additional attributes for the models cannot be stored
- Misusing the xes standard

**Alternatives**

To be able to store additional attributes, a new format for the models can be introduced or additional json file 
can be used only for storing the additional attributes.

### Option B: Separate Full Alignments File in Human-Readable Format (e.g., JSON)

For each set of models for which an occurrence list is computed, a report is generated that includes:

- lpm set info (lpm set title, lpm set filename, lpm set count, etc.),
- event log info,
- aligned traces per LPM

#### Output

```ascii
result/
├── lpms/
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
├── log.xes
└── alignments.json
```

The alignment between the event log and the lpms is stored in a `json` file that contains, for each pair of an lpm and
trace, the move of every event in the trace: a synchronous move to the matched action t_x if the event is part of at
least one occurrence of the lpm, or a move on log (>>) otherwise. All occurrences of the lpm in the trace are thus
merged into one mapping, and it is not stored which events belong to the same occurrence. The event ids are used to
denote the
events in `log.xes` and the lpm ids are from the `lpms/` directory.

For each lpm, the concrete occurrence lists need to be reconstructed from the stored mappings.
#### Example:

**Input:**

$L = \langle \text{t1-e1}:a, \text{t1-e2}:b, \text{t1-e3}:a, \text{t1-e4}:c, \text{t1-e5}:d\rangle, \langle \text{t2-e1}:a, \text{t2-e2}:x, \text{t2-e3}:d\rangle$
(file1)

$lpm1$: a -> d (file2)

$lpm2$: a -> b -> d (file3) (or all lpms in one file)

**Output:**

Alignments in proposed file format:

```json
 {
  "meta": {
    "eventlog": "name-id",
    "lpm_set": "name-id",
    "variant": ["gapped-2", "local-4"]
  },
 "alignments": {
   "lpm1": {
     "t1": {
       "e1": "t_a", 
       "e2": ">>",
       "e3": "t_a",
       "e4": ">>", 
       "e5": "t_d"
     }, 
     "t2": {
       "e1": "t_a", 
       "e2": ">>", 
       "e3": "t_d"
     }
   }, 
   "lpm2": {
     "t1": {
       "e1": "t_a", 
       "e2": "t_b",
       "e3": ">>",
       "e4": ">>",
       "e5": "t_d"
     }, 
     "t2": {
       "e1": ">>",
       "e2": ">>",
       "e3": ">>"
     }
   }
 }
}
```

The reconstructed occurrence lists would be:

-
For $lpm1$: $\{\langle \text{t1-e1}:a, \text{t1-e5}:d \rangle,\langle \text{t1-e3}:a, \text{t1-e5}:d \rangle, \langle \text{t2-e1}:a, \text{t2-e3}:d \rangle\}$
- For $lpm2$: $\{\langle \text{t1-e1}:a, \text{t1-e2}:b, \text{t1-e5}:d \rangle\}$

**Pros**
- Alignments are directly available

**Cons**

- Problematic when one event is in two alignments of the same LPM. Reconstruction needs to be done.
- The entire event log is duplicated for each LPM

**Alternatives**

- Same as with Option A, where each event occurs once, but in a separate alignment file in JSON format.
- Same as this option, but if each event has a unique id, there will be no need for the traces in the hierarchy.

### Option C: Separate Occurrence List File in Human-Readable Format (e.g., JSON)

For each set of models for which an occurrence list is computed, a report is generated that includes:
- lpm set info,
- event log info,
- occurrence list

#### Output

```ascii
result/
├── lpms/
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
├── log.xes
└── alignments.json
```

The alignment between the event log and the lpms is stored in a `json` file that contains all optimal alignments between
each pair of an lpm and trace. Each alignment is a list of `[event, action]` pairs: the matched event and the action
of the LPM it is matched to. The event ids are used to denote the events in `log.xes`, the lpm ids are from the
`lpms/` directory, and the action ids are the ones defined in the Input.

For each LPM, the occurrences are directly available.
#### Example:

**Input:**

$L = \langle \text{t1-e1}:a, \text{t1-e2}:b, \text{t1-e3}:a, \text{t1-e4}:c, \text{t1-e5}:d\rangle, \langle \text{t2-e1}:a, \text{t2-e2}:x, \text{t2-e3}:d\rangle$

$lpm1$: a -> d

$lpm2$: a -> b -> d

**Output:**
```json
{ 
 "meta": {
	 "eventlog": "name-id",
	 "lpm_set": "name-id",
	 "variant": ["gapped-2", "local-4"]
 },
 "alignments": {
   "lpm1": {
     "alignment1": [
       [
         "t1-e1",
         "t_a"
       ],
       [
         "t1-e5",
         "t_d"
       ]
     ],
     "alignment2": [
       [
         "t1-e3",
         "t_a"
       ],
       [
         "t1-e5",
         "t_d"
       ]
     ],
     "alignment3": [
       [
         "t2-e1",
         "t_a"
       ],
       [
         "t2-e3",
         "t_d"
       ]
     ]
   },
   "lpm2": {
     "alignment1": [
       [
         "t1-e1",
         "t_a"
       ],
       [
         "t1-e2",
         "t_b"
       ],
       [
         "t1-e5",
         "t_d"
       ]
     ]
   }
 }
}
```

**Pros**
- Occurrence lists are directly available
- Additional LPM attributes can be stored

**Cons**
- Events are multiplied for each alignment and LPM pair

### Option D: Separate Occurrence Table in a Columnar Format (e.g., Parquet)

The occurrence lists of Option C, stored as a table with one row per event per occurrence, next to a small metadata
file:

- lpm set info, event log info and variation in `meta.json`,
- occurrence table in `occurrences.parquet` (or `occurrences.csv`)

#### Output

```ascii
result/
├── lpms/
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
├── log.xes
├── meta.json
└── occurrences.parquet
```

`meta.json` contains the same information as `meta` in Options B and C. Each row of `occurrences.parquet` says that
the event `event` of trace `trace` is part of the occurrence `occurrence` of the LPM `lpm_id`, matched to the
action `action`. The event, lpm and action ids are the ones defined in the Input.

For each LPM, the occurrences are directly available by grouping the rows on `lpm_id` and `occurrence`.

#### Example:

**Input:**

$L = \langle \text{t1-e1}:a, \text{t1-e2}:b, \text{t1-e3}:a, \text{t1-e4}:c, \text{t1-e5}:d\rangle, \langle \text{t2-e1}:a, \text{t2-e2}:x, \text{t2-e3}:d\rangle$

$lpm1$: a -> d

$lpm2$: a -> b -> d

**Output:**

| lpm_id | occurrence | trace | event | action |
|--------|------------|-------|-------|--------|
| lpm1   | 1          | t1    | e1    | t_a    |
| lpm1   | 1          | t1    | e5    | t_d    |
| lpm1   | 2          | t1    | e3    | t_a    |
| lpm1   | 2          | t1    | e5    | t_d    |
| lpm1   | 3          | t2    | e1    | t_a    |
| lpm1   | 3          | t2    | e3    | t_d    |
| lpm2   | 1          | t1    | e1    | t_a    |
| lpm2   | 1          | t1    | e2    | t_b    |
| lpm2   | 1          | t1    | e5    | t_d    |

**Pros**

- Occurrence lists are directly available
- Can be read and written row by row (streaming)
- Columnar formats like Parquet compress well and can be queried directly (e.g., with SQL in DuckDB or with pandas),
  without loading the whole file

**Cons**

- Not human-readable without tools (unless CSV is used, which gives up the compression and the query performance)
- Events are multiplied for each alignment and LPM pair (as in Option C)
- Additional LPM attributes need a second table
- Needs a Parquet library in Java

### Option E: Occurrence Table in an Embedded Database (e.g., SQLite or DuckDB)

The occurrence table of Option D, stored in a single embedded database file (e.g., SQLite or DuckDB) instead of a
Parquet file, together with:

- the metadata of `meta.json` in a `meta` table,
- indexes that give direct access to the occurrences both by LPM and by event

#### Output

```ascii
result/
├── lpms/
│   ├── lpm_1.pnml
│   ├── lpm_2.pnml
│   ├── ...
│   ├── lpm_n.pnml
├── log.xes
└── alignments.db
```

`alignments.db` contains the following tables and indexes:

```sql
CREATE TABLE meta
(
  key   TEXT PRIMARY KEY, -- eventlog, lpm_set, variant
  value TEXT
);

CREATE TABLE occurrences
(
  lpm_id     TEXT,
  occurrence INTEGER,
  trace      TEXT,
  event      TEXT,
  action     TEXT,
  PRIMARY KEY (lpm_id, occurrence, event) -- access by LPM
);

CREATE INDEX occurrences_by_event
  ON occurrences (trace, event, lpm_id); -- access by trace and event
```

Each row of `occurrences` has the same meaning as a row of `occurrences.parquet` in Option D. The event, lpm and action
ids are the ones defined in the Input.

#### Example:

**Input:**

$L = \langle \text{t1-e1}:a, \text{t1-e2}:b, \text{t1-e3}:a, \text{t1-e4}:c, \text{t1-e5}:d\rangle, \langle \text{t2-e1}:a, \text{t2-e2}:x, \text{t2-e3}:d\rangle$

$lpm1$: a -> d

$lpm2$: a -> b -> d

**Output:** the table `occurrences` contains the same rows as the table in the example of Option D, and the table
`meta` contains:

| key      | value             |
|----------|-------------------|
| eventlog | name-id           |
| lpm_set  | name-id           |
| variant  | gapped-2, local-4 |

**Pros**

- Occurrence lists are directly available (as in Option D)
- Rows can be inserted, updated and deleted in place, within transactions, without rewriting the file
- The indexes give fast access both by LPM and by event or trace, and queries combining both directions (e.g., which
  LPMs share events with a given LPM) can be answered with SQL
- Aggregates (e.g., the number of occurrences or traces per LPM) can be computed with SQL without reading all rows
  into the application
- A single file, which is easy to share; SQLite has a mature JDBC driver that runs on Java 8

**Cons**

- Not human-readable without tools
- Events are multiplied for each alignment and LPM pair (as in Options C and D)
- Each index stores a copy of its columns, so the file is larger than the Parquet file of Option D; SQLite stores rows,
  not columns, so it also compresses less and scans the whole table more slowly
- DuckDB stores columns and compresses better, but whether its JDBC driver runs on Java 8 is not verified, and its file
  format compatibility across versions has to be checked
- The JDBC drivers contain native libraries, which have to be available for every platform ProM runs on
- Only one process can write to the file at a time

## Analysis

The options are evaluated against the use cases in
[Local Alignment Storage: Use Cases](../use-cases/local-alignment-storage.md) and against non-functional criteria.
The evaluation is based on reasoning about how each option can access the data, not on measurements; the estimates
should be confirmed with a benchmark.

### Assumptions

- The event log is only referenced, also in the options whose output contains `log.xes`. Use cases that need event
  data (UC-R2 needs the events of an activity) get it from the event log loaded by the caller.
- The trace, event, LPM and action ids are stored as integers; `t<i>-e<j>`, `lpm1` and `t_a` are only the notation of
  this document.
- A local alignment has about 4 synchronous moves on average (LPMs cover up to five activities), i.e., about 4 events.
- A query on a file reads the file; there is no in-memory index built beforehand by the application. Otherwise, every
  option reduces to "read everything, then query in memory", which the use cases explicitly try to avoid.
- The options are rated in the following variants:
  - **A**: as described; the coverage queries (UC-R2, UC-R4, UC-R6, UC-R9) assume the annotated event log is loaded,
    since it is the event log itself
  - **B**: as described
  - **C**: as described
  - **D**: Parquet sorted by `lpm_id`, `trace`, `occurrence`, compressed with ZSTD, one file per write batch, and
    deleted LPMs listed in `meta.json` (filtered out when reading, removed when the files are compacted)
  - **D′**: D, plus a second copy of the table sorted by `trace`, `event`
  - **E-SQLite**: Option E in SQLite, with `occurrences` as a `WITHOUT ROWID` table (stored in primary key order)
  - **E-DuckDB**: Option E in DuckDB, rows inserted in `lpm_id` order

### Ratings

Each cell rates an option for the groups S / M / L of the [scale](../use-cases/local-alignment-storage.md#scale), with
the targets of that group:

- ✓: meets the target
- ~: works, but meets the target only at the low end of the group (e.g., because it needs a full scan or a rewrite)
- ✗: misses the target, or cannot return the correct result

### Use Cases

| Use case                             | A                                | B                                  | C                           | D                                      | D′                                      | E-SQLite                       | E-DuckDB                               |
|--------------------------------------|----------------------------------|------------------------------------|-----------------------------|----------------------------------------|-----------------------------------------|--------------------------------|----------------------------------------|
| **R1** alignments of an LPM          | ✗ ✗ ✗ not stored              | ✗ ✗ ✗ ties merged               | ~ ✗ ✗ parse until the LPM | ✓ ✓ ✓ skips to the LPM's row groups | ✓ ✓ ✓ as D                           | ✓ ✓ ✓ primary key range     | ✓ ✓ ✓ skips to the LPM's row groups |
| **R2** LPMs per event of an activity | ✓ ~ ✗ stored per event         | ✗ ✗ ✗ full parse of a huge file | ~ ✗ ✗ full parse          | ~ ✗ ✗ full scan of 3 columns         | ~ ~ ✗ skips only for rare activities   | ✓ ~ ~ index lookup per event  | ~ ✗ ✗ full scan (join)               |
| **R3** events of an LPM action       | ✗ ✗ ✗ actions not stored      | ✗ ✗ ✗ full parse of a huge file | ~ ✗ ✗ parse until the LPM | ✓ ✓ ✓ skips to the LPM's row groups | ✓ ✓ ✓ as D                           | ✓ ✓ ✓ primary key range     | ✓ ✓ ✓ skips to the LPM's row groups |
| **R4** LPMs of an event              | ✓ ~ ✗ stored per event         | ✗ ✗ ✗ full parse of a huge file | ~ ✗ ✗ full parse          | ~ ✗ ✗ full scan of 3 columns         | ✓ ✓ ✓ skips to the event's row group | ✓ ✓ ✓ event index           | ✓ ✓ ~ event index (to verify)        |
| **R5** LPMs by occurrence support    | ✗ ✗ ✗ not stored              | ✗ ✗ ✗ ties merged               | ~ ✗ ✗ full parse          | ✓ ✓ ~ scan of 2 compressed columns   | ✓ ✓ ~ as D                            | ~ ✗ ✗ full scan of rows      | ✓ ✓ ~ scan of 2 compressed columns   |
| **R6** LPMs by trace support         | ✓ ~ ✗ from the loaded log      | ✗ ✗ ✗ full parse of a huge file | ~ ✗ ✗ full parse          | ✓ ✓ ~ scan of 2 compressed columns   | ✓ ✓ ~ as D                            | ~ ✗ ✗ full scan of rows      | ✓ ✓ ~ scan of 2 compressed columns   |
| **R7** full read                     | ✗ ✗ ✗ not stored              | ✗ ✗ ✗ ties merged               | ✓ ~ ~ streaming parse      | ✓ ✓ ✓ streams row groups            | ✓ ✓ ✓ as D                           | ✓ ~ ✓ full scan of rows      | ✓ ✓ ✓ full scan                     |
| **R8** alignments in a trace         | ✗ ✗ ✗ not stored              | ✗ ✗ ✗ ties merged               | ~ ✗ ✗ full parse          | ~ ✗ ✗ full scan                      | ✓ ✓ ✓ skips to the trace's row group | ✓ ✓ ✓ event index           | ✓ ✓ ~ event index (to verify)        |
| **R9** LPMs overlapping an LPM       | ✓ ~ ✗ from the loaded log      | ✗ ✗ ✗ full parse of a huge file | ~ ✗ ✗ full parse          | ~ ✗ ✗ full scan (join)               | ~ ~ ✗ near-full scan of the copy       | ✓ ~ ~ index lookup per event  | ~ ✗ ✗ full scan (join)               |
| **W1** add an LPM                    | ✗ ✗ ✗ rewrite of the log      | ✗ ✗ ✗ rewrite of a huge file    | ~ ✗ ✗ rewrite of the file | ✓ ✓ ✓ new file                      | ✓ ✓ ✓ two new files                  | ✓ ✓ ~ insert, index updates  | ✓ ✓ ~ insert, index updates          |
| **W2** add alignments to an LPM      | ✗ ✗ ✗ rewrite of the log      | ✗ ✗ ✗ rewrite of a huge file    | ~ ✗ ✗ rewrite of the file | ✓ ✓ ✓ new file                      | ✓ ✓ ✓ two new files                  | ✓ ✓ ~ insert, index updates  | ✓ ✓ ~ insert, index updates          |
| **W3** reconcile with a changed log  | ✗ ✗ ✗ rewrite of the log      | ✗ ✗ ✗ rewrite of a huge file    | ~ ✗ ✗ rewrite of the file | ~ ✗ ✗ rewrite of all files           | ~ ✗ ✗ rewrite of all files            | ✓ ✓ ~ update via event index | ✓ ~ ~ update (to verify)              |
| **W4** bulk write                    | ✗ ✗ ✗ cannot store alignments | ✗ ✗ ✗ cannot store ties         | ✓ ~ ~ streaming write      | ✓ ✓ ✓ streams row groups            | ✓ ✓ ~ second copy needs a full sort   | ✓ ~ ~ index build             | ✓ ✓ ~ index build                    |
| **W5** delete an LPM                 | ✗ ✗ ✗ rewrite of the log      | ✗ ✗ ✗ rewrite of a huge file    | ~ ✗ ✗ rewrite of the file | ✓ ✓ ✓ listed as deleted             | ✓ ✓ ✓ as D                           | ✓ ✓ ~ delete, index updates  | ✓ ✓ ~ delete, index updates          |

### Notes

- **Ties (A, B):** A stores, per event, only which LPMs cover it, and B merges all alignments of an LPM in a trace into
  one mapping. Neither can return the individual (tied) alignments, so both fail every use case that needs them (UC-R1,
  UC-R5, UC-R7, UC-R8, UC-W4). The coverage use cases (UC-R2, UC-R4, UC-R6, UC-R9) do not need individual
  alignments: A answers them directly once the annotated log is loaded, but the per-event lists of LPM ids grow with
  the number of LPMs, so the loaded log does not scale beyond S. B stores an entry for every pair of an LPM and an
  event, i.e., the event log once per LPM, which makes the file too large to parse within the targets even at S.
- **Full parse (B, C):** a JSON file cannot be read partially, so every query parses it up to the data it needs, or
  completely. This only meets the targets for small files, and every write rewrites the file.
- **Event-centric queries (UC-R2, UC-R4, UC-R8, UC-R9):** these decide between D and E. A table sorted by LPM, as in
  D, cannot skip any data when looking for an event, so these queries scan the whole table. D′ solves this by storing
  the data twice, E by an index. UC-R2 and UC-R9 look up many events at once (all events of an activity, all events
  covered by an LPM), which are spread over the whole event log; for frequent activities and large LPMs, they touch a
  large part of the data in every option.
- **Aggregates (UC-R5, UC-R6):** in a columnar format, the counts per LPM only read two compressed columns, of which
  `lpm_id` compresses to almost nothing when sorted. SQLite has to read all rows. Any option can also store the counts
  per LPM (in `meta.json`, a table, or the JSON file), which makes these queries trivial, but then the counts have to be
  kept up to date by every write, which is easiest with transactions (E).
- **Writes (UC-W1, UC-W2, UC-W5):** D handles them without in-place updates by writing a new file per batch and
  listing deleted LPMs in `meta.json`. The price is that the number of files grows, which slows down reading, so the
  files have to be compacted (rewritten) from time to time. E updates in place, but every insert and delete also
  updates the indexes, which slows down at L.
- **UC-W3** can only be done in place in E; all other options rewrite the stored data. Since UC-W3 is marked as
  probably unnecessary, it should not weigh much.
- **DuckDB indexes:** whether DuckDB uses its index for the lookups in UC-R4 and UC-R8, and how its updates of indexed
  columns behave (UC-W3), has to be verified. For joins over many events (UC-R2, UC-R9), it is assumed to scan the
  table, as D does.

### Non-functional Criteria

| Criterion                                  | A                                              | B                           | C                           | D                                                                             | D′                        | E-SQLite                             | E-DuckDB                                      |
|--------------------------------------------|------------------------------------------------|-----------------------------|-----------------------------|-------------------------------------------------------------------------------|---------------------------|--------------------------------------|-----------------------------------------------|
| Human-readable                             | ✓ (XML)                                       | ✓                          | ✓                          | ✗ (✓ as CSV, without compression)                                           | ✗                        | ✗                                   | ✗                                            |
| Stores the full alignment content and ties | ✗                                             | ✗                          | ✓                          | ✓                                                                            | ✓                        | ✓                                   | ✓                                            |
| Size per alignment (rough estimate)        | ≤ 140 B (≤ 40 B compact), on top of the log    | ~15 B per (LPM, event)      | ~100 B                      | ~10–20 B                                                                      | ~20–40 B                  | ~100–150 B                           | ~50 B                                         |
| Size at S (rough estimate)                 | ≤ 14 GB (≤ 4 GB compact) + log                 | 1.5–150 GB                  | 0.1–10 GB                   | 10 MB–2 GB                                                                    | 20 MB–4 GB                | 0.1–15 GB                            | 50 MB–5 GB                                    |
| Size at L (rough estimate)                 | ≤ 14 TB (≤ 4 TB compact) + log                 | 1.5–150 TB                  | 0.1–10 TB                   | 10 GB–2 TB                                                                    | 20 GB–4 TB                | 0.1–15 TB                            | 50 GB–5 TB                                    |
| Streaming read and write                   | ~ (OpenXES loads the whole log)                | ~ (streaming JSON parser)   | ~ (streaming JSON parser)   | ✓ (row groups)                                                               | ✓                        | ✓ (cursors)                         | ✓                                            |
| Files for the alignments                   | 1 (the annotated log)                          | 1                           | 1                           | `meta.json` + 1 per write batch                                               | `meta.json` + 2 per batch | 1                                    | 1                                             |
| Java 8                                     | ✓ OpenXES (used by ProM)                      | ✓ Jackson, Gson            | ✓ Jackson, Gson            | ✓ parquet-java 1.16.0 with Hadoop 3.3.0 jars (~24 MB), verified in ProM 6.15 | ✓ as D                   | ✓ sqlite-jdbc, not verified in ProM | ? duckdb_jdbc, Java 8 support not verified    |
| Python                                     | ✓ pm4py                                       | ✓ json (standard library)  | ✓ json (standard library)  | ✓ pyarrow, pandas, Polars, DuckDB                                            | ✓ as D                   | ✓ sqlite3 (standard library)        | ✓ duckdb                                     |
| Rust                                       | ✓ process_mining                              | ✓ serde_json               | ✓ serde_json               | ✓ parquet (arrow-rs), Polars                                                 | ✓ as D                   | ✓ rusqlite                          | ✓ duckdb                                     |
| Native libraries needed in Java            | no                                             | no                          | no                          | yes for ZSTD (zstd-jni, bundled per platform), no for GZIP                    | as D                      | yes, bundled per platform            | yes, bundled per platform                     |
| Readable by other tools                    | ✓ process mining tools (ignore the attribute) | ~ any JSON tool, own schema | ~ any JSON tool, own schema | ✓ pandas, R, Spark, Polars, DuckDB                                           | ✓ as D                   | ✓ any SQLite client                 | ~ DuckDB only                                 |
| Format stability                           | ✓ XES (IEEE 1849) standard, own attribute     | ~ own schema                | ~ own schema                | ✓ Apache Parquet, open standard                                              | ✓ as D                   | ✓ stable file format since 2004     | ~ compatibility across versions to be checked |

The sizes assume about 4 events per alignment and the alignment counts of the groups (S: 1M–100M, L: 1B–100B).

### Parquet in ProM (spike)

A spike wrote and read 200,000 rows of the occurrence table of D, with ZSTD, from a plugin in ProM 6.15 (Java 1.8.0_161,
`ProMClassLoader`):

- **Works on Java 8** with parquet-java 1.16.0 and a minimal set of Hadoop 3.3.0 jars, without a Hadoop installation
  (`LocalOutputFile`, `LocalInputFile`). All rows are read back unchanged.
- **Dependencies:** 14 jars, about 24 MB, of which `zstd-jni` (about 7 MB, native libraries for all platforms),
  `hadoop-common` (about 4 MB) and `parquet-column` (about 3 MB) are the largest.
- **Time:** about 0.1 s to write and 0.1 s to read the 200,000 rows; the first write in a ProM session takes 7–11 s
  more, for loading the classes and the native ZSTD library.
- **Logging:** another ProM package (apromore) brings logback without a configuration, which logs everything at DEBUG
  to the console. Parquet then logs every written value, and the write takes about 270 s instead of 0.1 s. The writer
  should therefore set the `org.apache.parquet` and `org.apache.hadoop` loggers to WARN before Parquet is loaded.
- **Shared libraries:** ProM loads some of the libraries from other packages or from its own `lib` (SLF4J 1.7.6 from
  apromore, Guava 16, commons-collections), not the versions we ship. This works with the current packages, but can
  break when other packages change.

### Summary

- **A and B drop out:** neither stores the individual alignments, so neither can return the tied alignments that are
  kept by definition. A is still a useful *view* for the coverage queries, which can be exported from any other
  option.
- **C** works only at the low end of S: every query is a full parse and every write a rewrite. It remains useful as a
  human-readable export.
- **D** is the best fit for the LPM-centric queries, the aggregates, the full read and write, the size, and the use from
  Python and Rust. Its weakness is the event-centric queries (UC-R2, UC-R4, UC-R8, UC-R9), which scan the whole table.
  Its library works on Java 8 in ProM (see [Parquet in ProM](#parquet-in-prom-spike)).
- **D′** fixes UC-R4 and UC-R8 by storing the data twice, but not UC-R2 and UC-R9.
- **E-SQLite** is the best fit for the event-centric point queries and all writes, and its library supports Java 8,
  though it is not verified in ProM. Its weaknesses are the aggregates, the full scans, and the size, which is about ten
  times that of D.
- **E-DuckDB** combines the columnar strengths of D with indexes and in-place writes, but its index behavior and its
  Java 8 support are not verified.

## Decision

> **Decided:** one logical data model in three formats (C, D, E) — no single option fits readability, size and
> updates at once.

The local alignments are described by one **logical data model**, which can be stored in one of **three
formats**.

**Logical data model:**

- metadata: the referenced event log, the LPM set (with their fingerprints and actions) and the alignment variant; the
  event log, the LPM set and the aligned LPMs are described and checked as defined
  in [ADR-0003](0003-consistency-with-inputs.md),
- a set of occurrences, each stored independently of the others. An occurrence belongs to one LPM and one trace, and
  consists of the events of that trace that it matches, each with the action of the LPM it is matched to. All
  occurrence are stored separately.

**Formats:**

- **C (JSON):** the occurrence lists of Option C, with the metadata in the `meta` object. It is
  human-readable, and is limited to results of up to 1,000,000 local alignments (about 100 MB); writing a larger result
  in this format is refused.
- **D (Parquet):** the occurrence table of Option D, sorted by `lpm_id`, `trace`, `occurrence`, with one file per write
  batch and the deleted LPMs listed in `meta.json`. It can optionally contain a second copy of the table sorted by
  `trace`, `event` (D′), which is used for the event-centric queries when present and ignored otherwise. The event log,
  the LPM set and the variant are stored in `meta.json`; the details of the LPMs are in the tables `lpms` and `actions`,
  written as Parquet files in the same batches as the occurrences.
- **E (SQLite):** the tables and indexes of Option E, with `occurrences` as a `WITHOUT ROWID` table. The event log, the
  LPM set and the variant are stored in `meta` (with JSON values); the details of the LPMs in the tables `lpms` and
  `actions`.

Each format stores the complete logical data model, so the formats can be converted into each other without loss.

As a rough guideline: C for small results that should be inspected or shared as text, D for large results and for the
analysis in other tools (e.g., Python, Rust), and E for results that are updated often or are mostly queried by event
or trace.

## Consequences

**Positive**

- The format can be chosen per result, depending on whether readability, size or updates matter most.
- Analyses are written against the logical data model and do not depend on the format.
- Results in D and E can be read in Python and Rust with standard libraries, without our code.
- Stored alignments can be checked against the event log and the LPM set they are used with (see
  [ADR-0003](0003-consistency-with-inputs.md)).

**Negative**

- Three readers and writers have to be implemented, tested and maintained. Every format has to pass the same tests,
  including that writing and reading back returns the same content (UC-W4), and that converting between the formats
  is lossless.
- The formats differ in what they do well: C rewrites the whole file on every write, D has to be compacted from time
  to time and rewritten for UC-W3, and D′ doubles the size of D.
- New dependencies: parquet-java and a part of Hadoop (about 24 MB, including the native ZSTD library) for D, and
  `sqlite-jdbc`, which contains native libraries, for E. In ProM, the D writer has to set the Parquet and Hadoop loggers
  to WARN, and some shared libraries are loaded from other packages (see [Parquet in ProM](#parquet-in-prom-spike)).

## References

- [IEEE Std 1849-2023, *IEEE Standard for eXtensible Event Stream (XES) for Achieving Interoperability in Event Logs
  and Event Streams*](https://ieeexplore.ieee.org/document/7740858) (Option A, format stability)
- [Apache Parquet: File Format](https://parquet.apache.org/docs/file-format/) (Option D, format stability)
- [parquet-java](https://github.com/apache/parquet-java) (Java library of D, see
  [Parquet in ProM](#parquet-in-prom-spike))
- [zstd-jni](https://github.com/luben/zstd-jni) (native ZSTD library of D)
- [SLF4J: Multiple bindings were found on the class path](https://www.slf4j.org/codes.html#multiple_bindings)
  (logging in ProM, see [Parquet in ProM](#parquet-in-prom-spike))
- [SQLite: Clustered Indexes and the WITHOUT ROWID Optimization](https://www.sqlite.org/withoutrowid.html) (format E)
- [sqlite-jdbc](https://github.com/xerial/sqlite-jdbc) (Java library of E-SQLite, Java 8, native libraries)
- [DuckDB: Java (JDBC) Client](https://duckdb.org/docs/api/java) (Java library of E-DuckDB, Java 8 support not
  verified)

## Unresolved Questions

- Do the estimates hold? The limit of C (1,000,000 local alignments) and the sizes in the analysis are estimates, not
  measurements; a benchmark at S is to confirm them.
- Does `sqlite-jdbc` work in ProM? Like `zstd-jni` in D, it loads a native library, but unlike D, E has not been
  tried in ProM (see [Parquet in ProM](#parquet-in-prom-spike)).
