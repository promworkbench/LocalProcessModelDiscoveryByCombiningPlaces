# Local Alignment Storage: Use Cases

The purpose of the following use cases is to evaluate Local Alignment storage formats for a set of LPMs and an Event
Log.

- **Data unit**: local alignment
- **Scale**: 9 combinations of the number of LPMs and the size of the event log, grouped into S, M and L (see
  [Scale](#scale))
- **Variation**: one storage holds the local alignments of exactly one variation (e.g., gapped-2, local-4); alignments
  of different variations are kept in separate storages
- **Event log**: the event log is not part of the storage; the storage only references it (e.g., by name or ID), and
  use cases that need event data, such as activities or attribute values, read it from the referenced event log

## Terms

- **Activity:** the name of an event in the event log (`concept:name`)
- **Event:** one execution of an activity in the event log, identified by (trace ID, position in trace)
- **Action:** an element of an LPM that can be matched to an event, independent of the modelling language of the LPM,
  e.g., a visible transition in a Petri net, a leaf in a process tree, or a task in BPMN. Silent elements (e.g.,
  τ-transitions, τ-leaves, gateways) are not actions, since they are never matched to an event.
  - Each action has a label, which is the activity it represents. Several actions of the same LPM may have the same
    label, so an action is identified by an ID that is unique within its LPM, not by its label.
- **Local alignment:** an alignment of an LPM with a part of a trace, consisting of
  - synchronous moves: an event matched to an action of the LPM,
  - moves on log: an event that is skipped; where these are allowed (e.g., none, or a bounded gap between matched
    events) is determined by the variation,
  - moves on model are not allowed, i.e., every action executed in the alignment is matched to an event.

  If several local alignments are optimal for the same part of a trace (ties), all of them are stored. For example, for
  the LPM $a \rightarrow d$ and the trace $\langle a, b, a, c, d \rangle$, both the alignment matching the first $a$
  and the one matching the second $a$ are stored.
- **Full alignment content:** since moves on model are not allowed, a local alignment is fully described by its trace
  and the (event, action) pairs of its synchronous moves; its moves on log follow from the events in between and the
  event log.

## Scale

The scale is determined by two dimensions, each with three sizes:

| Size | Number of LPMs | Event log (events) | Example event logs                               |
|------|----------------|--------------------|--------------------------------------------------|
| 1    | 1,000          | 0.1–1M             | BPI Challenge 2012, Road Traffic Fine Management |
| 2    | 10,000         | 1–10M              | BPI Challenge 2017, BPI Challenge 2019           |
| 3    | 100,000        | 10–100M            | industrial event logs                            |

The number of local alignments of an LPM grows with the size of the event log. We assume 1,000–10,000 local alignments
per LPM for an event log of size 1, and ten times more for each next size (ties included). The total number of local
alignments of a combination is then the number of LPMs times the number of local alignments per LPM:

| LPMs \ Event log | 0.1–1M events   | 1–10M events    | 10–100M events  |
|------------------|-----------------|-----------------|-----------------|
| **1,000**        | **S**: 1M–10M   | **S**: 10M–100M | **M**: 100M–1B  |
| **10,000**       | **S**: 10M–100M | **M**: 100M–1B  | **L**: 1B–10B   |
| **100,000**      | **M**: 100M–1B  | **L**: 1B–10B   | **L**: 10B–100B |

The combinations are grouped by their total number of local alignments:

- **S** (up to 100M local alignments): 1,000 LPMs with an event log of size 1 or 2, and 10,000 LPMs with an event log
  of size 1
- **M** (100M–1B local alignments): 1,000 LPMs with an event log of size 3, 10,000 LPMs with an event log of size 2,
  and 100,000 LPMs with an event log of size 1
- **L** (more than 1B local alignments): 10,000 LPMs with an event log of size 3, and 100,000 LPMs with an event log of
  size 2 or 3

The performance targets in the use cases apply to group S. For the other groups, they are relaxed as follows:

| Group | Queries and single-LPM writes (all except UC-R7, UC-W4) | Whole-storage operations (UC-R7, UC-W4)              |
|-------|---------------------------------------------------------|------------------------------------------------------|
| S     | as stated in the use case                               | as stated in the use case                            |
| M     | a few seconds                                           | less than an hour                                    |
| L     | less than a minute                                      | possible without loading the whole storage in memory |

## Use Cases

### UC-R1 - Query by LPM (full retrieval)

- **Context:** you want to compute support, coverage, or any other measure for an LPM so you need to access its
  alignments
- **Operation:** retrieve all alignments belonging to a given LPM
- **Return:** full alignment content for each matching alignment
- **Entry point:** LPM
- **Access direction:** LPM-centric (given an LPM → its alignments)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R2 - Query by Activity grouped by Events (set of LPMs per event)

- **Context:** you want to analyze the contexts in which an activity occurs. For this, you want to know each event of
  that activity by which LPMs is covered. For example, events in the same context will be mostly covered by one subset
  of LPMs while events from a different context will be covered by a different subset of LPMs.
- **Operation:** given an activity $a$, for each event of $a$ in the event log, list the LPMs that cover it
  - An LPM covers an event if there exists a local alignment for which the event is mapped to an action of the LPM
- **Return:** grouped by individual event → set of covering LPM IDs
- **Entry point:** activity
- **Access direction:** activity/event-centric (given an activity/event → covering LPMs)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R3 - Query by LPM Action

- **Context:** for a specific action in an example LPM, you might be interested in some event attribute distribution
  based on all the events from that action covered by the given LPM. For example, what is the distribution of the amount
  values of an action *Create Traffic Fine* in an LPM illustrating that the fine is paid within 10 minutes.
- **Operation:** given a particular LPM and one of its actions, retrieve all events that action maps to across the log
  in the context of the LPM
- **Return:** for each event of that action covered by the LPM, its location in the log = (trace ID, position in trace)
- **Entry point:** LPM + action
- **Access direction:** action-centric (given an LPM + action → mapped events)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R4 - Query by Event (set of LPMs per event)

- **Context:** you want to find an explanation or analyze the contexts in which an event occurs. For this, you want to
  know by which LPMs is the event covered.
- **Operation:** given an event $e$, list the LPMs that cover it
  - An LPM covers an event if there exists a local alignment for which the event is mapped to an action of the LPM
- **Return:** set of covering LPM IDs
- **Entry point:** event
- **Access direction:** event-centric (given an event → covering LPMs)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R5 - Query by LPM Occurrence Support

- **Context:** you are not interested in all LPMs, but only those with support above $100$. You don't want to read all
  LPMs and then filter the ones that satisfy this requirement.
- **Operation:** given a support threshold $sup$, list the LPMs that satisfy it
  - An LPM satisfies the threshold if it has more than $sup$ alignments
- **Return:** set of LPM IDs
- **Entry point:** threshold
- **Access direction:** LPM-centric
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R6 - Query by LPM Trace Support

- **Context:** you are not interested in all LPMs, but only those who occur in more than a $100$ traces. You don't want
  to read all LPMs and then filter the ones that satisfy this requirement.
- **Operation:** given a support threshold $sup$, list the LPMs that satisfy it
  - An LPM satisfies the threshold if it has alignments with more than $sup$ traces
- **Return:** set of LPM IDs
- **Entry point:** threshold
- **Access direction:** LPM-centric
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R7 - Full read

- **Context:** you want to open a stored result, e.g., to show all LPMs with their alignments in the LPM Discovery
  Result view, or to compute measures for all LPMs at once
- **Operation:** read all LPMs together with all of their alignments
- **Return:** every LPM ID with the full alignment content of each of its alignments
- **Entry point:** none (whole storage)
- **Access direction:** complete, sequential read
- **Performance target:** a few minutes for group S (see [Scale](#scale))
- **Success criteria:** all stored alignments are read correctly + within performance budget

### UC-R8 - Query by Trace (alignments of all LPMs in a trace)

- **Context:** you want to inspect a single trace, e.g., to show it with all LPMs that occur in it overlaid on its
  events, or to explain how the behavior in that trace is composed of LPMs
- **Operation:** given a trace $t$, retrieve all alignments of all LPMs in $t$
- **Return:** for each LPM that has alignments in $t$, its LPM ID with the full alignment content of each of those
  alignments
- **Entry point:** trace
- **Access direction:** trace-centric (given a trace → the alignments of all LPMs in it)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R9 - Query by LPM Overlap (LPMs sharing events with an LPM)

- **Context:** you want to find out how an LPM relates to the other LPMs, e.g., to detect redundant LPMs that describe
  the same behavior, or LPMs that together describe a bigger part of the process. For this, you want to know which
  other LPMs cover the same events as the given LPM.
- **Operation:** given an LPM $X$, list the other LPMs that overlap with it
  - An LPM overlaps with $X$ if there is an event that is covered both by $X$ and by the LPM
- **Return:** set of overlapping LPM IDs, each with the number of shared events
- **Entry point:** LPM
- **Access direction:** LPM-centric, then event-centric (given an LPM → its covered events → the other LPMs covering
  them)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-W1 - Add a new LPM with all its alignments

- **Context:** the initial discovery covered only a subset of all activities in the event log, and afterward new LPMs
  were discovered for the remaining activities.
- **Operation:** write a new LPM together with all of its alignments in one shot (batch already exists)
- **Result:** stored state now includes the new LPM and its alignments
- **Entry point:** LPM
- **Access direction:** LPM-centric, write
- **Performance target:** a few seconds per operation, preferably less than a second
- **Success criteria:** new LPM + alignments durably stored; existing data untouched

### UC-W2 - Update an existing LPM with new alignments

- **Context:** the source event log has grown purely additively (new traces/events appended); the new alignments may
  reference this new material. Existing traces/events are unchanged, so prior alignments and their (trace ID, position)
  locators stay valid.
- **Operation:** add a batch of new alignments to an LPM that is already stored
- **Result:** stored state now includes the new alignments of the existing LPM
- **Entry point:** LPM
- **Access direction:** LPM-centric, update
- **Performance target:** a few seconds per operation, preferably less than a second
- **Success criteria:** new alignments associated with the existing LPM; retrievable together with prior
  alignments via UC-R1

### UC-W3 - Update an existing LPM and existing alignments

- **Context:** existing traces/events in the source log change, not just grow; some already-stored alignments may
  reference stale or shifted event locations, and the (trace ID, position) locators UC-R3 relies on may no longer point
  where they did
- **Operation:** reconcile stored alignments when the source log's existing material changes
- **Result:** stored state now is in sync with the updated event log
- **Entry point:** LPM + alignment
- **Access direction:** LPM/alignment-centric, update
- **Performance target:** a few seconds per operation, preferably less than a second
- **Success criteria:** updated alignments for the LPM in sync with the event log
- **Note:** This might be too much of an ask and is probably 99% unnecessary feature

### UC-W4 - Bulk write

- **Context:** the discovery has just finished and produced the complete set of LPMs with all of their alignments,
  which should be stored for later analysis or sharing
- **Operation:** write all LPMs together with all of their alignments in one shot into a new, empty storage
- **Result:** stored state contains exactly the given LPMs and their alignments
- **Entry point:** none (whole storage)
- **Access direction:** complete, sequential write
- **Performance target:** a few minutes for group S (see [Scale](#scale))
- **Success criteria:** all LPMs + alignments durably stored + within performance budget; reading them back with UC-R7
  returns the same content

### UC-W5 - Delete an LPM

- **Context:** after inspecting the discovered LPMs, some of them are not interesting (e.g., they are redundant or
  have a low score) and should be removed from the stored result
- **Operation:** delete a given LPM together with all of its alignments
- **Result:** stored state no longer includes the LPM or any of its alignments
- **Entry point:** LPM
- **Access direction:** LPM-centric, delete
- **Performance target:** a few seconds per operation, preferably less than a second
- **Success criteria:** the LPM and its alignments are no longer returned by any query; the other LPMs and their
  alignments are untouched
