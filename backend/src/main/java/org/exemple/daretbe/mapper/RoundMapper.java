package org.exemple.daretbe.mapper;

import org.exemple.daretbe.dto.round.RoundResponse;
import org.exemple.daretbe.entity.Round;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = MembershipMapper.class)
public interface RoundMapper {

    @Mapping(target = "expectedAmount", source = "payoutAmount")
    @Mapping(target = "recipient", source = "beneficiaryMembership")
    RoundResponse toResponse(Round round);
}
