package org.exemple.daretbe.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.exemple.daretbe.entity.ContributionProof;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContributionProofRepository extends JpaRepository<ContributionProof, Long> {

    Optional<ContributionProof> findByContributionId(Long contributionId);

    List<ContributionProof> findAllByContributionIdIn(Collection<Long> contributionIds);
}
