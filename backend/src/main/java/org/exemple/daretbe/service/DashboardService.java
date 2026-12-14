package org.exemple.daretbe.service;

import org.exemple.daretbe.dto.dashboard.DashboardResponse;

public interface DashboardService {

    DashboardResponse getDashboard(Long userId);
}
