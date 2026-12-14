package org.exemple.daretbe.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.exemple.daretbe.dto.dashboard.DashboardResponse;
import org.exemple.daretbe.security.UserPrincipal;
import org.exemple.daretbe.service.DashboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Dashboard", description = "Aggregated dashboard summary for the authenticated user")
@RestController
@RequestMapping("/api/v1/me")
@RequiredArgsConstructor
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Get aggregated dashboard summary for the authenticated user")
    @ApiResponse(
            responseCode = "200",
            description = "Dashboard summary",
            content = @Content(
                    mediaType = "application/json",
                    schema = @Schema(implementation = DashboardResponse.class),
                    examples = @ExampleObject(
                            value = """
                                    {
                                      "groupsCount": 2,
                                      "totalSaved": 2500.00,
                                      "thisMonth": {
                                        "amount": 1000.00,
                                        "previousMonthAmount": 500.00,
                                        "changePercent": 100
                                      },
                                      "nextPayment": {
                                        "groupId": 1,
                                        "groupName": "Family Daret",
                                        "roundNumber": 2,
                                        "dueDate": "2026-12-15",
                                        "amount": 1000.00,
                                        "daysLeft": 13,
                                        "overdue": false
                                      },
                                      "nextPayout": {
                                        "groupId": 1,
                                        "groupName": "Family Daret",
                                        "roundNumber": 3,
                                        "expectedDate": "2027-01-15",
                                        "expectedAmount": 4000.00,
                                        "daysLeft": 44
                                      },
                                      "progress": {
                                        "confirmedAmount": 2500.00,
                                        "expectedAmount": 6000.00,
                                        "percent": 42
                                      },
                                      "groups": [
                                        {
                                          "id": 1,
                                          "name": "Family Daret",
                                          "memberCount": 4,
                                          "status": "ACTIVE",
                                          "role": "ORGANIZER",
                                          "collectedAmount": 3000.00,
                                          "potAmount": 4000.00
                                        }
                                      ],
                                      "recentTransactions": [
                                        {
                                          "type": "CONTRIBUTION",
                                          "description": "Cotisation \\"Family Daret\\" — Tour #1",
                                          "amount": 1000.00,
                                          "direction": "OUT",
                                          "date": "2026-12-01T10:15:00Z",
                                          "groupId": 1
                                        }
                                      ]
                                    }
                                    """)))
    @GetMapping("/dashboard")
    public ResponseEntity<DashboardResponse> getDashboard(
            @AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(dashboardService.getDashboard(principal.getId()));
    }
}
