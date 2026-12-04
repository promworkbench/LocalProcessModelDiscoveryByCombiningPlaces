---
Status: Draft
Date: 2026-08-07
Authors: VikiPeeva
Reviewers: <!-- @handle, @handle -->
Replaces:
Superseded by:
---

# ADR-XXXX: LPM Set Data Storage Format

## Context

We need to store _sets of Local Process Models (LPMs)_, e.g., the result of an LPM discovery, so that they can be read
again later by our own tools and external ones.

LPMs are usually small models covering on average up to five activities, but for a single event log thousands can be
discovered. Besides the model itself, an LPM can optionally come with additional information:

- scores (e.g., fitting windows, trace support, lift), each with a value and a normalized value,
- the data the scores are computed from (e.g., transition and passage counts).

The set itself can also have information that does not belong to a single LPM, but is valuable on group level.
For example, metadata on how the LPMs were discovered (the event log, the algorithm and its parameters), or some
set-level scores.

The occurrences of the LPMs in an event log are stored separately, in the format decided in
[ADR-0001](0001-lpm2log-storage-format.md), and are out of scope here. That storage references the LPM set in its
metadata, the LPMs by their ID, and the actions of an LPM by their ID within the LPM (see the
[use cases](../use-cases/local-alignment-storage.md#terms)). These IDs therefore have to be kept when an LPM set is
stored and read again.

We need to decide which format (or formats) is the format in which LPM sets are stored and exchanged. More than one
format can be chosen, e.g., one for exchange and one that keeps all information.

## Decision Drivers

The choice affects (in order of importance):

- portability: the LPM set can be read by other tools (ProM, PM4Py, …) without our code, ideally using standard
  formats,
- completeness: the LPMs (with the IDs of the LPMs and their actions) and the metadata on how they were discovered can
  be restored; scores optionally,
- language independence (nice to have): LPMs in other modelling languages than Petri nets can be stored,
- extensibility: new scores and attributes can be stored without changing the format,
- storage efficiency: the size does not explode with the additional information,
- long-term maintenance cost: the format does not change with our Java classes,
- partial access (future): a single LPM or only the scores can be read without reading the whole set.

Expected access patterns for the data currently are:

- Complete read/write, e.g., after a discovery, or as input of the alignment with an event log
  ([ADR-0001](0001-lpm2log-storage-format.md))
- Reading only the scores, e.g., to rank, filter or compare LPMs
- Reading a single LPM by its ID, e.g., to show the model of an LPM whose occurrences are read from the alignment
  storage (UC-R1, UC-R3 and UC-R8 in the [use cases](../use-cases/local-alignment-storage.md#use-cases))
- Adding and deleting single LPMs, so that the set stays in sync with the alignment storage (UC-W1 and UC-W5 in the
  [use cases](../use-cases/local-alignment-storage.md#use-cases))

## Options Considered

<!-- One sub-section per option. Use the same structure for each so they are
     easy to compare. Add a rough complexity or cost indicator if relevant. -->

### Option A: ZIP of PNML Files with a CSV of Scores

Each LPM is stored as an accepting Petri net in its own PNML file. A CSV file lists all LPMs with their scores. All
files are packed into one ZIP file. This is the format of `ZipLPMExporter` (ProM export `zip`, import with
`LPMResultZipImportPlugin`).

#### Output

```ascii
lpms.zip
├── lpms.<lpm_id_1>.pnml
├── lpms.<lpm_id_2>.pnml
├── ...
├── lpms.<lpm_id_n>.pnml
├── lpms.csv
└── lpms-coverage.csv      (optional)
```

The prefix of every entry (`lpms` above) is the name of the ZIP file up to the first `.`. The id of an LPM is the
UUID that is assigned to it during the discovery.

- `<prefix>.<lpm_id>.pnml`: the LPM as an accepting Petri net (net, initial marking and final markings).
- `<prefix>.csv`: one row per LPM, with the columns `Name` (the PNML file name), `Short String` (the places of the LPM
  as `(inputs | outputs)`, sorted), one column per score (`Fitting Windows Score`, `Trace Support Score`,
  `Lift Score`), each followed by its normalized value (`<score> (normalized)`), and `Aggregated Score`. A missing
  score is an empty cell.
- `<prefix>-coverage.csv`: only written if the event coverage was computed during the discovery. It has one row per
  LPM and one column per covered event, named `<variantId>_<eventIndex>`. A cell holds the number of traces of the
  variant if the LPM covers the event, and `0` otherwise.

All other information about an LPM (e.g., the passage usage of the places, the histograms used for the scores) is not
stored.

#### Example:

**Input:**

$lpm1$: a -> d, with id `5f40...df7a`

$lpm2$: a -> b -> d, with id `9c1e...02b4`

**Output:**

```ascii
lpms.zip
├── lpms.5f40...df7a.pnml
├── lpms.9c1e...02b4.pnml
└── lpms.csv
```

`lpms.csv`:

```csv
Name,Short String,Fitting Windows Score,Fitting Windows Score (normalized),Trace Support Score,Trace Support Score (normalized),Lift Score,Lift Score (normalized),Aggregated Score
lpms.5f40...df7a.pnml,(a | d),0.62,0.62,0.5,0.5,1.8,0.64,0.59
lpms.9c1e...02b4.pnml,(a | b)(b | d),0.31,0.31,0.5,0.5,2.4,0.71,0.51
```

**Pros**

- The LPMs are in a standard format (PNML) that other tools (ProM, PM4Py) can read without our code
- The scores can be read with any CSV tool (Excel, pandas) without reading the models
- The LPMs and their scores, the most important information, are restored
- One file per LPM, so the structure can also hold LPMs in other modelling languages (e.g., a `.ptml` or `.bpmn` file
  per LPM), and a single LPM can be read without reading the others
- The size grows only with the models and the scores, not with the data the scores are computed from

**Cons**

- No metadata on how the LPMs were discovered (event log, algorithm, parameters) is stored; there is no file for it
  in the ZIP
- The IDs of the actions (transitions) are not kept: the transitions are written to PNML only with their label, and
  the import gives them new random IDs, so an alignment storage that references actions by ID
  ([ADR-0001](0001-lpm2log-storage-format.md)) no longer matches the LPMs after a round trip
- The structure (the naming of the entries, the CSV columns) is only defined by the code, so other tools have to
  know it to link the scores to the models
- The link between the CSV and the PNML files is only by file name, so the CSV has to be kept consistent with the
  PNML files by hand
- The score columns are fixed in code; a new score needs a change of the exporter and the importer
- Only the value and normalized value of the scores are stored; the other evaluation results (e.g., event, transition
  and passage coverage), the data the scores are computed from (so they cannot be recomputed or aggregated differently),
  the attributes of the covered events, the grouping of the LPMs and the passage usage of the places are lost
- The coverage CSV has one column per covered event, so it gets very wide for large logs

**Alternatives**

- Store the models in another model format (BPMN, process tree) next to or instead of PNML
- Store the scores in Parquet instead of CSV (typed columns, compressed)
- Store a manifest (e.g., JSON) with the LPM ids, file names and scores instead of the CSV

### Option B: Single JSON File of the Discovery Result

The discovery result (the LPMs with all their information) is serialized to one JSON file with Gson. This is the format
of `JsonExporter` (ProM export `json`, import with `LPMResultJsonImportPlugin`).

#### Output

```ascii
lpms.json
```

The JSON has the class of the result (`attributeClass`) and the result itself (`data`). The result contains the list of
LPMs; each LPM has its id, places (with input and output transitions, tokens, whether it is final and the additional
information of the place), transitions, arcs and its additional information (the evaluation results with the result and
the normalized result, and the data used to compute them, e.g., histograms of transition and passage counts). The JSON
follows the fields of the Java classes, so there is no separate schema.

#### Example:

**Input:**

$lpm1$: a -> d, with id `5f40...df7a`

**Output:**

```json
{
  "attributeClass": "StandardLPMDiscoveryResult",
  "data": {
    "lpms": [
      {
        "id": "5f40...df7a",
        "places": [
          {
            "id": "3e93...a439",
            "inputTransitions": [
              {
                "id": "c96e...4239",
                "label": "a",
                "invisible": false
              }
            ],
            "outputTransitions": [
              {
                "id": "6a34...cd59",
                "label": "d",
                "invisible": false
              }
            ],
            "numTokens": 0,
            "isFinal": false,
            "additionalInfo": {
              "passageUsage": [
                [
                  {
                    "inTr": "a",
                    "outTr": "d"
                  },
                  6
                ]
              ]
            }
          }
        ],
        "transitions": {
          "a": {
            "id": "c96e...4239",
            "label": "a",
            "invisible": false
          },
          "d": {
            "id": "6a34...cd59",
            "label": "d",
            "invisible": false
          }
        },
        "arcs": [
          ...
        ],
        "additionalInfo": {
          ...
        }
      }
    ]
  }
}
```

**Pros**

- All information of each LPM is stored and can be restored (including all evaluation results and the data they
  were computed from)
- The IDs of the LPMs and of their actions (transitions) are kept
- New scores and attributes are stored without a change of the exporter
- One file, which can be parsed with any JSON library

**Cons**

- The JSON follows our Java classes and contains their names (`attributeClass`, `className`), and the Petri nets are
  not in a standard model format, so other tools can parse the file but need to know our code to interpret it
- No metadata on how the LPMs were discovered is stored: the input of the discovery is `transient`, and the
  configuration is not part of the result (`StandardLPMDiscoveryResult.getConfig()` is not implemented)
- Set-level results are not stored either (e.g., the event coverage of the LPM set, which Option A does store),
  since they are `transient`
- The structure of an LPM is specific to Petri nets (places, transitions, arcs); other modelling languages need new
  classes, which change the format
- The format changes when the Java classes change, e.g., older files
  (`data/lpms/artificialSmall_est0.9_3models.json`) have `elements` and `sorted` at the top level instead of
  `attributeClass` and `data`
- The size grows with the data the scores are computed from, not only with the models:
  `data/lpms/bpi2012_res10939-20250822.json` has 562 LPMs and is 126 MB, most of it 822,577 serialized activity
  objects (`className`/`originalObject`); `data/lpms/artificialBig.json` is 1.2 GB
- The whole file has to be parsed to read one LPM or only the scores

**Alternatives**

- Define a JSON Schema for the format, independent of the Java classes
- JSON Lines (one LPM per line), so LPMs can be read one by one
- Compress the file (e.g., `lpms.json.gz`)

### Option C: <Name>

<!-- One-line description -->

**Pros**
- 

**Cons**
- 

## Decision

<!-- Leave blank while Status is Draft or In Review.
     State what was decided and, critically, why this option over the others.
     Reference the decision drivers above. -->

> **Decided:** Option X — <one sentence rationale>

## Consequences

<!-- What becomes easier or harder as a result of this decision?
     Include follow-up actions or open questions if any. -->

**Positive**
- 

**Negative / Trade-offs**
- 

**Follow-up actions**

- [ ] 

## References

<!-- Links to benchmarks, tickets, prior discussions, external documentation. -->

-

### Prior Art

<!-- References to how others dealt with similar problems. In this section, you might reference standards from which 
you could draw inspiration.-->

## Unresolved Questions