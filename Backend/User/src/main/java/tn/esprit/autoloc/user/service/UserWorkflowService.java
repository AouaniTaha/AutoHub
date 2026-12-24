package tn.esprit.autoloc.user.service;

import tn.esprit.autoloc.user.dto.SellerReputationDto;
import tn.esprit.autoloc.user.dto.UserDashboardDto;

public interface UserWorkflowService {
    UserDashboardDto getUserDashboard(Long userId);
    SellerReputationDto getSellerReputation(Long userId);
    void suspendUser(Long userId, String reason);
    void activateUser(Long userId);
    void incrementUserSales(String userUuid);
    void incrementUserSales(Long userId);
    void updateUserReputation(String userUuid, Double saleAmount);
}
