# Spotter sessions and shared Trainer foundation

Spotter accepts an exercise/reps/sets voice configuration, counts down, and waits
for GO. During a set, PAUSE preserves reps and active time; RESUME continues.
STOP saves the current set. FINISH WORKOUT saves an active or paused set and ends
the workout. Between sets, the summary stays visible until GO starts the next set.
After completion, NEW WORKOUT returns to voice configuration. Buttons are fallbacks
for the same actions. Opening history or leaving the app pauses an active set.

Completed sets persist locally across app restarts. An unfinished set is preserved
while the coordinator is alive, but is not restored after process death. Spotter
counts at a fixed cadence, not from observed movement; summaries label this clearly.

Shared building blocks in `data/session`:

- `WorkoutSetRecord`: session ID, source, targets, counted reps, weight, active
  duration and early completion. Trainer can use `source = "trainer"`.
- `WorkoutHistory`: durable daily JSONL records; unknown fields and malformed
  lines are tolerated. Existing Spotter logs remain readable with default fields.
- `SessionCommand`: common voice action vocabulary.
- `ActiveSetClock`: monotonic timing that excludes paused time.
- `ui/SessionSummary`: presentation accepts records from either workflow.

SpotterStore keeps its existing private `spotter` directory for compatibility.
A future Trainer integration should supply the shared history repository, map its
voice commands onto the same session actions, and create records only on explicit
set completion. Do not require buttons for Trainer's session workflow.

Phone acceptance checks:

1. Say "squat, 3 reps, 2 sets". After countdown, say GO.
2. Pause after a rep; wait, then resume. Reps must continue and rest time must not
   enter the set duration.
3. Say STOP. Confirm target/actual reps, duration, and early-finish status.
4. Wait on the summary; the next set must not start automatically. Say GO.
5. Say FINISH WORKOUT. Open history, relaunch the app, and confirm saved sets remain.
6. Background the app mid-set, return, then resume explicitly.
7. Verify spoken prompts do not trigger commands through the microphone; test
   built-in speaker and headphones with the selected voice/language.
