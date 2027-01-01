# Knowledge management with uncertainty

The module answers two questions for the next technician: *what is probably wrong?* and *which fix really works?* It
always shows how much evidence stands behind the answer.

## Three layers

| Layer | Examples | Rule |
|---|---|---|
| Facts | symptom present / absent / not checked, confirmed or ruled-out cause, repair tried, feedback, reported return | Recorded by people, never recalculated |
| Evidence | the current `outcome_decisions` row of each repair | The only rows that are counted |
| Knowledge | reliability of a solution, ranking of causes, recurrence rates | Calculated when read; never stored or typed in |

## When a repair counts

| Situation | Result |
|---|---|
| Intervention completed, technician reports "Solved" or "Not sure" | Nothing yet: observation period of the equipment type |
| Technician reports "Partly improved" | Partial success (technician check) |
| Technician reports "Not solved" | Failed (technician check) |
| Period over, requester explicitly says it is still fixed | Full success |
| Period over, manager or expert records a measurement | Full success |
| Period over, nobody answers or no monitoring data | Nothing: "Unconfirmed" |
| Return reported | "Disputed" until a manager or an expert rules; never on their own repair |
| Ruling "same fault", during the period | Problem returned (replaces an earlier success) |
| Ruling "same fault", after the period | The success stands; the return feeds the recurrence rate only |
| Ruling "different fault" | Dispute closed; full success only if the period is over, otherwise still waiting |
| Ruling "cannot tell", during the period | Inconclusive: counts for nothing |

The rules are in `knowledge/OutcomeRules.java`, and PostgreSQL triggers (V11) enforce them again for any write that
bypasses the application. Feedback and decisions are append-only: a decision can be superseded, never edited.

## Reliability of a solution (`knowledge/Reliability.java`)

Full success, partial success and failure (failed or returned) follow a Dirichlet distribution:

```
estimate(k) = (count(k) + 2 × start(k)) / (N + 2)          start = 50% full, 25% partial, 25% failed
```

* The uncertainty is the **95% credible interval** of full success, from Beta(full + 2·start, rest). It is not a fourth
  outcome. In Subjective Logic, `2 / (N + 2)` is the uncertainty mass; it is already included in the estimate.
* Expert opinions only move the starting value of full success between 20% and 80% (average of the opinions), so their
  influence fades as results arrive. They are never counted as repairs.
* Examples: no repair 50% (3–98%); 5 successes and 5 failures 50% (23–77%); 6 full, 3 partial, 1 failed 58% (31–83%).

## Possible causes (`knowledge/CauseRanking.java`)

Each cause has its own yes/no naive Bayes model, learned from solved requests on the same type of equipment. Several
causes can be confirmed on one request; each case counts once per model, so scores do not add up to 100%.

* Probabilities are smoothed with (k+1)/(n+2). "Not checked" is ignored, never read as "absent".
* Symptoms of the same *phenomenon* share one vote, because naive Bayes would otherwise count them twice.
* A ruled-out cause is removed by learning only from past cases without it.
* A request ruled to be the same fault coming back is not learned twice.
* Causes are ranked only from 10 solved cases (setting). Similar cases (Case-Based Reasoning,
  `knowledge/CaseSimilarity.java`) are shown without a minimum.

## Repair assistant (`service/RepairAssistant.java`)

Shown on the intervention. It works on the local database only: it is not a language model and no data leaves the server.

* Once at least one symptom is checked and enough cases exist, causes are ranked by the model above.
* Before that, the words of the problem are compared with past problems on the same type of equipment (TF-IDF and cosine,
  `knowledge/ProblemText.java`; common French words are understood). Each close case votes for its cause, with 15% more weight on
  the same machine. The page says that this is a first idea; "Likely" needs three agreeing cases and half of the votes.
* A repair that failed, or whose problem returned, on this very machine is named, and another one is proposed when it exists.
* A fault found at least twice in 12 months on the machine raises a warning to look for the root cause.
* Nothing is proposed when no past problem is close enough.

The technician talks with it (`service/AssistantDialogue.java`). The message is recognised with word lists in English, French and
some Tunisian, accepting one typing mistake in long words:

* A sign named completely ("the intake filter indicator is red", "no hissing near the outlet") is recorded and the ranking is
  updated. A partly named sign is confirmed with a yes or no first. Managers can talk to it too, but record nothing.
* Questions about the cause, the steps, the reasons, the history or the next possibility are answered from the same data as the
  panel. Costs, durations and tools are not in the history, so it says that it does not know.
* When nothing is recognised, it says so and lists the signs it knows. The conversation is kept in the web session only.

Every finished repair feeds it. `InterventionService.finish` saves the cause, the solution (a new one starts as a draft), the result
and the end of the work in one transaction. The result stays under observation until someone confirms it, as described above.

## Who can do what

| | Employee | Technician | Designated expert (per equipment type) | Manager | Admin |
|---|---|---|---|---|---|
| Report symptoms, confirm or report a return on own request | yes | yes | yes | yes | yes |
| Record symptoms, causes, repairs on own intervention | | yes | yes | | |
| Search solutions, write drafts | | yes | yes | yes | yes |
| Give an opinion (not on own solution) | | | yes | | |
| Publish, retire, rule on returns, record checks (not on own repair) | | | yes | yes | yes |
| Insights, lists | | | | yes | yes |
| Designate experts, model settings | | | | | yes |

## Evaluation on simulated data

`src/test/java/evaluation/KnowledgeEvaluation.java` runs the production classes on 200 random simulated plants per
learning size. The simulation breaks the model's assumptions on purpose: dependent symptoms, 5% recording errors, 35%
unchecked symptoms, 10% double causes, 8% wrong confirmations. The threshold was chosen on tuning plants; the figures
below come from separate test plants. Full results: `docs/evaluation/*.csv` (repeat with `scripts\local.ps1 evaluate`).

| Solved cases | Most frequent cause | Certainty factors | 5 similar cases | Our model |
|---|---|---|---|---|
| 10 | 40.7% | 47.9% | 46.9% | **49.9%** |
| 20 | 41.3% | 53.4% | 50.6% | **55.6%** |
| 50 | 43.4% | 59.1% | 54.2% | **61.2%** |
| 200 | 44.8% | 64.2% | 57.0% | **65.4%** |

*Share of cases whose first suggestion is a true cause.*

What it shows, including what it does not:

* The gain over certainty factors is small but consistent (1 to 2.4 points, standard error 0.2 to 0.4). These factors are our own
  version, learned from the same cases; MYCIN took them from experts.
* Sharing one vote per phenomenon does **not** improve the ranking. It improves the probabilities: with 200 cases the
  calibration error falls from 2.1 to 0.5 points. The simulation gives the model the true phenomena, which favours it.
* Below 10 cases the probabilities are worse than simply using cause frequencies; at 10 they are only slightly
  better (Brier score 0.1434 against 0.1440 on tuning plants, 0.1286 against 0.1337 on test plants). Ten is a minimum, not
  a guarantee.
* With 10 cases the model is overconfident: scores around 94% are right about 75% of the time. The screen therefore calls
  the ranking a hint below 50 cases.
* The 95% interval contains the true rate 95% of the time when repairs are independent, but only 86 to 89% from five
  repairs on when they are grouped by machine. This is why the number of machines is always displayed.
* That 95% is a check of the calculation, not proof about real plants: the simulated success rates follow the same starting
  distribution as the model, and partial successes are not simulated.
* A wrong expert opinion costs up to 17 points of error after 1 repair and about 1 point after 20.

## Known limits

* The assistant's word comparison was checked with unit and integration tests, not measured on real repairs.
* All figures above, and `database/sample-knowledge.sql`, are simulated. No real plant was measured.
* When two fixes are combined, both receive the same result; the evidence list marks them as combined.
* People answer more often when something went wrong, so unanswered follow-ups may hide successes.
* "Partly improved" and "Not solved" rest on the technician's own check.
* Preventive work is not part of the evidence.
