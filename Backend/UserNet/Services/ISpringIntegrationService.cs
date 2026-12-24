using UserNet.DTOs.Integration;
using UserNet.DTOs.SpringServices;

namespace UserNet.Services;

public interface ISpringIntegrationService
{
    // Synchronous Feature 1: User Dashboard Aggregator
    Task<UserDashboardResponse> GetUserDashboardAsync(long userId);

    // Synchronous Feature 2: Seller Reputation Calculator
    Task<SellerReputationResponse> GetSellerReputationAsync(long userId);
}
