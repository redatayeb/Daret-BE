package org.exemple.daretbe.mapper;

import org.exemple.daretbe.dto.membership.MemberResponse;
import org.exemple.daretbe.dto.membership.MyGroupResponse;
import org.exemple.daretbe.entity.Membership;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface MembershipMapper {

    @Mapping(target = "userId", source = "user.id")
    @Mapping(target = "fullName", source = "user.fullName")
    @Mapping(target = "email", source = "user.email")
    MemberResponse toMemberResponse(Membership membership);

    @Mapping(target = "id", source = "group.id")
    @Mapping(target = "name", source = "group.name")
    @Mapping(target = "description", source = "group.description")
    @Mapping(target = "monthlyAmount", source = "group.monthlyAmount")
    @Mapping(target = "maxMembers", source = "group.maxMembers")
    @Mapping(target = "status", source = "group.status")
    @Mapping(target = "startDate", source = "group.startDate")
    @Mapping(target = "inviteCode", source = "group.inviteCode")
    @Mapping(target = "myRole", source = "role")
    @Mapping(target = "ownerId", source = "group.owner.id")
    @Mapping(target = "ownerFullName", source = "group.owner.fullName")
    @Mapping(target = "createdAt", source = "group.createdAt")
    @Mapping(target = "updatedAt", source = "group.updatedAt")
    MyGroupResponse toMyGroupResponse(Membership membership);
}
