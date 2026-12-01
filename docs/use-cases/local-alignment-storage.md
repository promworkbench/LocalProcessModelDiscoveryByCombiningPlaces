# Local Alignment Storage: Use Cases

The purpose of the following use cases is to evaluate Local Alignment storage formats for a set of LPMs and an Event
Log.

- **Data unit**: local alignment
- **Scale**: 1,000 LPMs × 1,000–10,000 local alignments each (~5–10M total)

## Use Cases

### UC-R1 - Query by LPM (full retrieval)

- **Context:** you want to compute support, coverage, or any other measure for an LPM so you need to access its
  alignments
- **Operation**: retrieve all alignments belonging to a given LPM
- **Return**: full alignment content for each matching alignment
- **Entry point:** LPM
- **Access direction:** LPM-centric (given an LPM → its alignments)
- **Performance target**: a few seconds per query, preferably less than a second
- **Success criteria**: correct retrieval + within performance budget

### UC-R2 - Query by Activity grouped by Events (set of LPMs per event)

- **Context:** you want to analyze the contexts in which an activity occurs. For this, you want to know each event of
  that activity by which LPMs is covered. For example, events in the same context will be mostly covered by one subset
  of LPMs while events from a different context will be covered by a different subset of LPMs.
- **Operation:** given an activity $a$, for each event of $a$ in the event log, list the LPMs that cover it
    - An LPM covers an event if there exists a local alignment for which the event is mapped to a transition in the
      model
- **Return:** grouped by individual event → set of covering LPM IDs (LPM identity only; transition not needed)
- **Entry point:** action
- **Access direction:** activity/event-centric (given an activity/event → covering LPMs)
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** correct retrieval + within performance budget

### UC-R3 - Query by LPM Action Element (e.g., transition)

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
    - An LPM covers an event if there exists a local alignment for which the event is mapped to a transition in the
      model
- **Return:** set of covering LPM IDs (LPM identity only; transition not needed)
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

### UC-W1 - Add a new LPM with all its alignments

- **Context:** the initial discovery covered only a subset of all activities in the event log, and afterward new LPMs
  were discovered for the remaining activities.
- **Operation:** write a new LPM together with all of its alignments in one shot (batch already exists)
- **Result:** stored state now includes the new LPM and its alignments
- **Entry point:** LPM
- **Access direction:** LPM-centric, write
- **Performance target:** a few seconds per query, preferably less than a second
- **Success criteria:** new LPM + alignments durably stored; existing data untouched

### UC-W2 - Update an existing LPM with new alignments

- **Context:** the source event log has grown purely additively (new traces/events appended); the new alignments may
  reference this new material. Existing traces/events are unchanged, so prior alignments and their (trace ID, position)
  locators stay valid.
- **Operation:** add a batch of new alignments to an LPM that is already stored
- **Result:** stored state now includes the new LPM and its alignments
- **Entry point:** LPM
- **Access direction:** LPM-centric, update
- **Performance target:** a few seconds per query, preferably less than a second
- **Success:** new alignments associated with the existing LPM; retrievable together with prior alignments via UC1

### UC-W3 - Update an existing LPM and existing alignments

- **Context:** existing traces/events in the source log change, not just grow; some already-stored alignments may
  reference stale or shifted event locations, and the (trace ID, position) locators UC3 relies on may no longer point
  where they did
- **Operation:** reconcile stored alignments when the source log's existing material changes
- **Result:** stored state now is in sync with the updated event log
- **Entry point:** LPM + alignment
- **Access direction:** LPM/alignment-centric, update
- **Performance target:** a few seconds per query, preferably less than a second
- **Success:** updated alignments for the LPM in sync with the event log
- **Note:** This might be too much of an ask and is probably 99% unnecessary feature
