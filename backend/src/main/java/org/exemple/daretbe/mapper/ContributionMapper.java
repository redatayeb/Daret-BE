package org.exemple.daretbe.mapper;

import org.exemple.daretbe.dto.contribution.ContributionResponse;
import org.exemple.daretbe.dto.contribution.ProofMetadataDto;
import org.exemple.daretbe.entity.Contribution;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = MembershipMapper.class)
public interface ContributionMapper {

    @Mapping(target = "roundId", source = "contribution.round.id")
    @Mapping(target = "roundNumber", source = "contribution.round.roundNumber")
    @Mapping(target = "dueDate", source = "contribution.round.dueDate")
    @Mapping(target = "member", source = "contribution.membership")
    @Mapping(target = "late", source = "late")
    @Mapping(target = "proof", source = "proof")
    ContributionResponse toResponse(Contribution contribution, boolean late, ProofMetadataDto proof);

    default ContributionResponse toResponse(Contribution contribution, boolean late) {
        return toResponse(contribution, late, null);
    }
}
