namespace UserNet.DTOs.Integration;

public class SellerReputationResponse
{
    public long UserId { get; set; }
    public string? UserUuid { get; set; }
    public string? FirstName { get; set; }
    public string? LastName { get; set; }
    public double? CurrentRating { get; set; }
    public int? TotalSales { get; set; }
    public int? TotalVehiclesSold { get; set; }
    public int? CompletedOrders { get; set; }
    public double? AverageOrderValue { get; set; }
    public string? ReputationLevel { get; set; }
    public List<ReputationFactorDto>? Factors { get; set; }
}

public class ReputationFactorDto
{
    public string? Factor { get; set; }
    public double? Weight { get; set; }
    public double? Score { get; set; }
    public string? Description { get; set; }
}
