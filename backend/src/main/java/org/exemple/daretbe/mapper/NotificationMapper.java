package org.exemple.daretbe.mapper;

import org.exemple.daretbe.dto.notification.NotificationResponse;
import org.exemple.daretbe.entity.Notification;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

    @Mapping(target = "read", expression = "java(notification.getReadAt() != null)")
    NotificationResponse toResponse(Notification notification);
}
