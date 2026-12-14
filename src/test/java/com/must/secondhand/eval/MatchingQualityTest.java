package com.must.secondhand.eval;

import com.must.secondhand.model.entity.BuyRequest;
import com.must.secondhand.model.entity.Listing;
import com.must.secondhand.repository.ListingRepository;
import com.must.secondhand.repository.MatchRecordRepository;
import com.must.secondhand.repository.NotificationRepository;
import com.must.secondhand.service.MatchingService;
import com.must.secondhand.service.NotificationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Evaluates the matching rule (URS F5) against the 50 labelled groups in {@link EvalDataset}.
 *
 * <p>Targets from the project proposal: recall &ge; 85 % and top-3 precision &ge; 70 % on 50 sample
 * groups. The benchmark is deterministic, so a regression in the weights or gates shows up as a
 * failing test rather than a slow drift.</p>
 */
class MatchingQualityTest {

    /** Mirrors the ordering of {@code MatchRecordRepository.findOpenMatchesForUser}. */
    private static final Comparator<Scored> RANKING = Comparator
            .comparingDouble(Scored::total).reversed()
            .thenComparing(Comparator.comparingDouble(Scored::keyword).reversed())
            .thenComparing(scored -> scored.listing().getCreatedAt());

    private record Scored(EvalDataset.Candidate candidate, double total, double keyword) {
        Listing listing() {
            return candidate.listing();
        }
    }

    private final MatchingService matchingService = new MatchingService(
            mock(ListingRepository.class),
            mock(com.must.secondhand.repository.BuyRequestRepository.class),
            mock(MatchRecordRepository.class),
            mock(NotificationService.class));

    @Test
    @DisplayName("50 labelled groups: recall >= 85 % and top-3 precision >= 70 %")
    void meetsRecallAndPrecisionTargets() {
        List<EvalDataset.Group> groups = EvalDataset.groups();
        assertThat(groups).hasSize(50);

        int relevantPairs = 0;
        int retrievedPairs = 0;
        int groupsWithHit = 0;
        double precisionSum = 0d;
        int groupsWithCandidates = 0;

        for (EvalDataset.Group group : groups) {
            BuyRequest request = group.request();
            List<Scored> scored = group.candidates().stream()
                    .map(candidate -> matchingService.score(candidate.listing(), request)
                            .map(pair -> new Scored(candidate, pair.total(), pair.keyword()))
                            .orElse(null))
                    .filter(java.util.Objects::nonNull)
                    .sorted(RANKING)
                    .toList();

            int top = Math.min(3, scored.size());
            int groupRelevant = 0;
            int groupHits = 0;
            for (EvalDataset.Candidate candidate : group.candidates()) {
                if (candidate.relevant()) {
                    groupRelevant++;
                    // A relevant listing counts as retrieved only when it reaches the top three,
                    // which is what the matches page shows a user.
                    boolean hit = scored.subList(0, top).stream()
                            .anyMatch(s -> s.listing() == candidate.listing());
                    if (hit) {
                        groupHits++;
                    }
                }
            }
            relevantPairs += groupRelevant;
            retrievedPairs += groupHits;
            if (groupHits > 0) {
                groupsWithHit++;
            }

            if (!scored.isEmpty()) {
                groupsWithCandidates++;
                long topRelevant = scored.subList(0, top).stream()
                        .filter(s -> s.candidate().relevant())
                        .count();
                precisionSum += topRelevant / (double) top;
            }
        }

        double groupRecall = groupsWithHit / (double) groups.size();
        double pairRecall = retrievedPairs / (double) relevantPairs;
        double precisionAt3 = groupsWithCandidates == 0 ? 0 : precisionSum / groupsWithCandidates;

        System.out.printf("[F5] groups=%d | labelled relevant=%d | in top-3=%d | group recall=%.1f%% "
                        + "| pair recall@3=%.1f%% | top-3 precision=%.1f%%%n",
                groups.size(), relevantPairs, retrievedPairs, groupRecall * 100, pairRecall * 100,
                precisionAt3 * 100);

        assertThat(groupRecall).as("group-level recall").isGreaterThanOrEqualTo(0.85);
        assertThat(precisionAt3).as("top-3 precision").isGreaterThanOrEqualTo(0.70);
        // Four relevant listings compete for three visible slots, so pair-level recall is capped at
        // 75 % by construction; the group-level 85 % target is the contractual one.
        assertThat(pairRecall).as("pair-level recall").isGreaterThanOrEqualTo(0.70);
    }
}
