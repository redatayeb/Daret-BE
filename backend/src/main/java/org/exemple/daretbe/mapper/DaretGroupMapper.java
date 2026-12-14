package org.exemple.daretbe.mapper;

import org.exemple.daretbe.dto.group.GroupResponse;
import org.exemple.daretbe.entity.DaretGroup;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface DaretGroupMapper {

    @Mapping(target = "ownerId", source = "owner.id")
    @Mapping(target = "ownerFullName", source = "owner.fullName")
    GroupResponse toResponse(DaretGroup group);
}
