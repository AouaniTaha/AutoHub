namespace UserNet.DTOs.Integration;

public class UserDashboardResponse
{
    public UserNet.DTOs.UserDto? User { get; set; }
    public List<VehicleSummaryDto>? Vehicles { get; set; }
    public List<OrderSummaryDto>? Orders { get; set; }
    public List<ListingSummaryDto>? Listings { get; set; }
    public int TotalPublishedVehicles { get; set; }
    public int TotalActiveOrders { get; set; }
    public int TotalListings { get; set; }
    public decimal TotalVehicleValue { get; set; }
    public decimal TotalOrderValue { get; set; }
}

public class VehicleSummaryDto
{
    public long Id { get; set; }
    public string? Vin { get; set; }
    public string? Brand { get; set; }
    public string? Model { get; set; }
    public string? Status { get; set; }
    public decimal? Price { get; set; }
}

public class OrderSummaryDto
{
    public long Id { get; set; }
    public string? Status { get; set; }
    public double? TotalAmount { get; set; }
    public string? CreatedAt { get; set; }
    public int ItemCount { get; set; }
}

public class ListingSummaryDto
{
    public long Id { get; set; }
    public string? Titre { get; set; }
    public string? Categorie { get; set; }
    public decimal? Prix { get; set; }
    public string? Etat { get; set; }
}
