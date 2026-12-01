# 0047. Budgets by compilation mode

- Status: accepted (owner, 2026-12-01)
- Concerns `docs/PERFORMANCE.md` §1 and `benchmark/budgets.json`: which limits the benchmarks' `…BaselineProfile` and
  `…CompilationNone` tests are checked against (`tools/benchmark/compare.py`).

## Context

Every benchmark runs twice: with the Baseline Profile installed (`…BaselineProfile`, the build users get) and with
nothing compiled ahead (`…CompilationNone`). The keys of `benchmark/budgets.json` were patterns such as
`ChatListScrollBenchmark.*`, which match both, so the build without a profile was held to the profiled build's
limits. On the committed baseline (`benchmark/baselines/galaxy-s24-ultra.json`, the owner's Galaxy S24 Ultra, v2.5.0)
`compare.py` failed on four misses, three of them `CompilationNone`: the chat list's P90 frame (9.3 ms, budget 8) and
frames over 32 ms (4, budget 0), and opening a chat (198.3 ms, budget 150). The gate was red for reasons that are not
regressions, so it was red or ignored (smoothness audit 2026-12, finding P3, fix-plan row 26).

## Decision

1. **The profiled budgets are unchanged.** Each key of `budgets.json` is narrowed to the `…BaselineProfile` tests
   (`StartupBenchmark.coldStartupBaselineProfile`, `ChatListScrollBenchmark.*BaselineProfile`, …) with §1's limits.
2. **The `…CompilationNone` tests get keys of their own**: the S24 Ultra baseline's `CompilationNone` figure plus
   about 20%, rounded to a readable step, and **never stricter than the profiled limit**; where the derived value
   would be stricter, the profiled limit is used. §1 shows them in a column of their own.

   | Benchmark | Metric | Baseline (`CompilationNone`) | Limit | Profiled limit |
   |---|---|---|---|---|
   | Cold start | `timeToFullDisplayMs.median` | 849.3 ms | 1200 ms | 1200 ms |
   | Warm start | `timeToFullDisplayMs.median` | 222.3 ms | 400 ms | 400 ms |
   | Chat list scroll | `frameDurationCpuMs.P90` | 9.33 ms | 11 ms | 8 ms |
   | Chat list scroll | `frameDurationCpuMs.over32msFrames` | 4 | 5 | 0 |
   | Chat list scroll | `frameOverrunMs.stutterPercent` | 0.40% | 0.5% | 0.5% |
   | Conversation scroll | `frameDurationCpuMs.P90` | 8.39 ms | 10 ms | 10 ms |
   | Conversation scroll | `frameOverrunMs.stutterPercent` | 0.11% | 0.5% | 0.5% |
   | Open chat | `openChatSumMs.median` | 198.3 ms | 250 ms | 150 ms |
   | Send message | `sendMessageSumMs.median` | 45.4 ms | 55 ms | 50 ms |

3. **`compare.py` warns about a test that matches no key** where its class has budgets, so a renamed test cannot go
   unbudgeted now that keys name single tests; it also reads a baseline file, to check its figures against the
   budgets.

## Consequences

- The profiled chat list's frame over 32 ms (1 frame, budget 0) stays a miss: a defect to trace for fix-plan row 6,
  not a budget to raise. `compare.py` fails on it until it is fixed.
- The `CompilationNone` limits come from the S24 Ultra, a 2024 flagship far faster than §1's 2022 mid-range reference
  device, not from that device: they bound what the build without a profile does on the owner's phone. The profiled
  budgets stay §1's.
- Both modes keep the 10% regression check against the baseline, which catches a slower `CompilationNone` build well
  before its looser limit.
- Alternatives not taken: no budget for `CompilationNone` (no ceiling at all for the build without a profile); one
  set of looser limits for both modes (it would relax the profiled budgets, which the owner ruled out).
