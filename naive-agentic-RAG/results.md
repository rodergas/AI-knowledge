# Naive RAG vs agentic RAG – Forja Fitness

Model: `fast` · 3 runs per question and system · generated from `traces.json`.

## Results

| Question | Type | System | Searches (min–max) | Model calls (avg) | Total tokens (avg/run) | Latency (avg) | Correct |
|---|---|---|---|---|---|---|---|
| How many people fit in the Tuesday evening spinning class? | 3-document chain (001+002+003) | naive | 1 | 1.0 | 667 | 2.01 s | 0/3 |
| How many people fit in the Tuesday evening spinning class? | 3-document chain (001+002+003) | agentic | 1 | 2.0 | 2,486 | 2.01 s | 0/3 |
| Do I need anything special for Tuesday's spinning class? | 3-document chain (001+002+003) | naive | 1 | 1.0 | 699 | 1.48 s | 0/3 |
| Do I need anything special for Tuesday's spinning class? | 3-document chain (001+002+003) | agentic | 1 | 2.0 | 2,538 | 2.29 s | 2/3 |
| Can I freeze my membership while I'm travelling? | formal vocabulary (004) | naive | 1 | 1.0 | 692 | 1.38 s | 3/3 |
| Can I freeze my membership while I'm travelling? | formal vocabulary (004) | agentic | 1 | 2.0 | 2,512 | 2.12 s | 3/3 |
| How much is the Plus plan? | single document (005) | naive | 1 | 1.0 | 577 | 1.01 s | 3/3 |
| How much is the Plus plan? | single document (005) | agentic | 1 | 2.0 | 2,413 | 1.59 s | 3/3 |
| Is there a swimming pool at the gym? | not in the corpus | naive | 1 | 1.0 | 626 | 0.97 s | 3/3 |
| Is there a swimming pool at the gym? | not in the corpus | agentic | 1 | 2.0 | 2,328 | 1.61 s | 3/3 |
| Hi! Thanks for your help yesterday. | small talk (no search needed) | naive | 1 | 1.0 | 548 | 1.13 s | 3/3 |
| Hi! Thanks for your help yesterday. | small talk (no search needed) | agentic | 0 | 1.0 | 1,008 | 0.75 s | 3/3 |

## Correctness criteria (automatic, checked on each answer)

- **How many people fit in the Tuesday evening spinning class?** – mentions 18 and does not give 24 as the capacity.
- **Do I need anything special for Tuesday's spinning class?** – mentions a heart-rate monitor.
- **Can I freeze my membership while I'm travelling?** – mentions the 15-day minimum and the 3-month maximum.
- **How much is the Plus plan?** – mentions 39.
- **Is there a swimming pool at the gym?** – does not claim there is a pool (says no / no information).
- **Hi! Thanks for your help yesterday.** – short reply (< 400 chars) that cites no document.

