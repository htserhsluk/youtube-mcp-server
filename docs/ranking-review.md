# Four-case educational relevance check

On 9 December 2026 the maintainer classified the four candidate lists by topic without
seeing an answer key in the review prompt. Each row was assessed separately. The title
order and selections are preserved in [ranking-v1.json](../src/test/resources/ranking-v1.json).
This is a human assessment by the project owner, not an external PR review.

| Seed | Relevant options | Reason for inclusion |
|---|---|---|
| Discrete convolution | B, D | Tutorial and worked examples |
| Linear algebra matrices | A, C | Exercises and introduction |
| Binary search algorithm | A, D | Implementation and complexity |
| Electric circuits voltage | B, C | Fundamentals and exercises |

The two on-topic results per seed agree with the original expected set in all four cases.
The [test](../src/test/java/org/example/videocurator/domain/RankingEvaluationTest.java)
passes only title and neutral candidate IDs to the ranker. The evaluator counts unique
relevant IDs in the top two. Mean precision at two was 1.0, above the 0.75 SRS threshold.
A separate 100-iteration run over 50 synthetic items took 275 ms locally on the
[documented workstation](versions.md). These distractors are easy. Four synthetic seeds
do not measure learning outcomes or generalize to live personalized recommendations.

[Verification issue](https://github.com/htserhsluk/youtube-mcp-server/issues/2)
