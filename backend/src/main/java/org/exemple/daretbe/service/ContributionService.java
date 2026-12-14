package org.exemple.daretbe.service;

import java.util.List;
import org.exemple.daretbe.dto.contribution.ContributionResponse;
import org.exemple.daretbe.dto.contribution.DeclareContributionRequest;
import org.exemple.daretbe.dto.contribution.RejectContributionRequest;

public interface ContributionService {

    List<ContributionResponse> listRoundContributions(Long roundId, Long requesterId);

    List<ContributionResponse> listMyContributions(Long groupId, Long requesterId);

    ContributionResponse declareContribution(
            Long contributionId, DeclareContributionRequest request, Long requesterId);

    ContributionResponse confirmContribution(Long contributionId, Long requesterId);

    ContributionResponse rejectContribution(
            Long contributionId, RejectContributionRequest request, Long requesterId);
}
