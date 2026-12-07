package com.devclimb.notification;

import java.util.List;

public record NotificationPageDTO(List<NotificationDTO> notifications, Integer nextCursor) {
}
