# Mutation Testing Report

Generated at: 2026-12-03T10:21:34.362020800Z

Source: `C:\Users\ROG\WorkBuddy\2026-12-01-14-22-06\smart-campus-secondhand\target\pit-reports\mutations.xml`

## Summary

Mutation Score = (KILLED + TIMED_OUT) / (KILLED + TIMED_OUT + SURVIVED).

NO_COVERAGE and invalid mutants are excluded from the score.

| Metric | Value |
|---|---:|
| Total mutants | 160 |
| Detected (killed + timed out) | 135 |
| Survived | 16 |
| No coverage | 9 |
| Invalid / run error | 0 |
| Mutation Score | 89.40% |
| Quality gate | PASS |

## By class

| Name | Total | Detected | Survived | No coverage | Score |
|---|---:|---:|---:|---:|---:|
| com.must.secondhand.service.AuthService | 28 | 27 | 1 | 0 | 96.43% |
| com.must.secondhand.service.MatchingService | 102 | 79 | 14 | 9 | 84.95% |
| com.must.secondhand.service.TextSimilarity | 30 | 29 | 1 | 0 | 96.67% |

## By mutation operator

| Name | Total | Detected | Survived | No coverage | Score |
|---|---:|---:|---:|---:|---:|
| BooleanFalseReturnValsMutator | 1 | 1 | 0 | 0 | 100.00% |
| BooleanTrueReturnValsMutator | 5 | 3 | 0 | 2 | 100.00% |
| ConditionalsBoundaryMutator | 8 | 6 | 2 | 0 | 75.00% |
| EmptyObjectReturnValsMutator | 5 | 3 | 1 | 1 | 75.00% |
| IncrementsMutator | 1 | 1 | 0 | 0 | 100.00% |
| MathMutator | 16 | 14 | 2 | 0 | 87.50% |
| NullReturnValsMutator | 4 | 3 | 0 | 1 | 100.00% |
| PrimitiveReturnsMutator | 4 | 4 | 0 | 0 | 100.00% |
| RemoveConditionalMutator_EQUAL_ELSE | 32 | 28 | 3 | 1 | 90.32% |
| RemoveConditionalMutator_EQUAL_IF | 32 | 28 | 3 | 1 | 90.32% |
| RemoveConditionalMutator_ORDER_ELSE | 8 | 6 | 2 | 0 | 75.00% |
| RemoveConditionalMutator_ORDER_IF | 8 | 7 | 1 | 0 | 87.50% |
| SwitchMutator | 1 | 1 | 0 | 0 | 100.00% |
| VoidMethodCallMutator | 35 | 30 | 2 | 3 | 93.75% |

## Surviving mutants

| ID | Class | Method | Line | Operator | Description |
|---|---|---|---:|---|---|
| M022 | com.must.secondhand.service.MatchingService | nullToEmpty | 294 | RemoveConditionalMutator_EQUAL_IF | removed conditional - replaced equality check with true |
| M023 | com.must.secondhand.service.MatchingService | nullToEmpty | 294 | EmptyObjectReturnValsMutator | replaced return value with "" for com/must/secondhand/service/MatchingService::nullToEmpty |
| M027 | com.must.secondhand.service.MatchingService | runAll | 174 | ConditionalsBoundaryMutator | changed conditional boundary |
| M029 | com.must.secondhand.service.MatchingService | runAll | 166 | RemoveConditionalMutator_EQUAL_ELSE | removed conditional - replaced equality check with false |
| M033 | com.must.secondhand.service.MatchingService | runAll | 174 | RemoveConditionalMutator_ORDER_ELSE | removed conditional - replaced comparison check with false |
| M034 | com.must.secondhand.service.MatchingService | runAll | 174 | RemoveConditionalMutator_ORDER_IF | removed conditional - replaced comparison check with true |
| M050 | com.must.secondhand.service.MatchingService | score | 100 | ConditionalsBoundaryMutator | changed conditional boundary |
| M051 | com.must.secondhand.service.MatchingService | score | 98 | MathMutator | Replaced double multiplication with division |
| M052 | com.must.secondhand.service.MatchingService | score | 98 | MathMutator | Replaced double multiplication with division |
| M066 | com.must.secondhand.service.MatchingService | score | 100 | RemoveConditionalMutator_ORDER_ELSE | removed conditional - replaced comparison check with false |
| M073 | com.must.secondhand.service.MatchingService | upsert | 191 | RemoveConditionalMutator_EQUAL_ELSE | removed conditional - replaced equality check with false |
| M080 | com.must.secondhand.service.MatchingService | upsert | 209 | RemoveConditionalMutator_EQUAL_IF | removed conditional - replaced equality check with true |
| M081 | com.must.secondhand.service.MatchingService | upsert | 209 | RemoveConditionalMutator_EQUAL_IF | removed conditional - replaced equality check with true |
| M098 | com.must.secondhand.service.MatchingService | upsert | 224 | VoidMethodCallMutator | removed call to com/must/secondhand/model/entity/MatchRecord::setStatus |
| M128 | com.must.secondhand.service.TextSimilarity | tokenize | 29 | RemoveConditionalMutator_EQUAL_ELSE | removed conditional - replaced equality check with false |
| M159 | com.must.secondhand.service.AuthService | register | 47 | VoidMethodCallMutator | removed call to com/must/secondhand/model/entity/User::setCreatedAt |

## Interpretation notes

- PIT mutates bytecode, so source-level javac failures are not applicable; `compile-failures.csv` is intentionally empty.
- NON_VIABLE, RUN_ERROR and MEMORY_ERROR entries are listed in `invalid-mutants.csv`, never counted as killed.
- Survived does not automatically mean equivalent. Review the branch and add a regression test only when the mutant changes observable behavior.
- PIT descriptions explain the bytecode mutation. Source snippets should be read at the reported file and line before writing the final course report.
