using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using UserNet.DTOs;
using UserNet.DTOs.Integration;
using UserNet.DTOs.SpringServices;
using UserNet.Exceptions;
using UserNet.Repositories;

namespace UserNet.Services;

public class SpringIntegrationService : ISpringIntegrationService
{
    private static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web);
    private readonly HttpClient _httpClient;
    private readonly IUserRepository _userRepository;
    private readonly Uri _gatewayUri;

    public SpringIntegrationService(
        HttpClient httpClient, IConfiguration configuration, IUserRepository userRepository)
    {
        _httpClient = httpClient;
        _userRepository = userRepository;
        var gatewayUrl = configuration["Gateway:Url"];
        if (!Uri.TryCreate(gatewayUrl, UriKind.Absolute, out var gatewayUri))
        {
            throw new InvalidOperationException("Gateway:Url must be configured as an absolute URL.");
        }

        _gatewayUri = new Uri(gatewayUri.ToString().TrimEnd('/') + "/");
    }

    public async Task<UserDashboardResponse> GetUserDashboardAsync(long userId)
    {
        var user = await _userRepository.GetByIdAsync(userId)
            ?? throw new ResourceNotFoundException($"User with ID '{userId}' not found.");

        var vehiclesTask = GetFromServiceAsync<List<VehicleDto>>(
            $"api/vehicles/owner/{userId}", "Vehicle");
        var ordersTask = GetFromServiceAsync<List<OrderDto>>(
            $"api/orders/buyer/{Uri.EscapeDataString(user.Uuid)}", "Order");
        var listingsTask = GetFromServiceAsync<ListingPageDto>(
            "api/listings?page=0&size=100", "Listings");

        await Task.WhenAll(vehiclesTask, ordersTask, listingsTask);
        var vehicles = await vehiclesTask;
        var orders = await ordersTask;
        var listings = await listingsTask;

        var vehicleSummaries = vehicles.Select(vehicle => new VehicleSummaryDto
        {
            Id = vehicle.Id,
            Vin = vehicle.Vin,
            Brand = vehicle.Brand,
            Model = vehicle.Model,
            Status = vehicle.VehicleStatus ?? vehicle.Status,
            Price = vehicle.Price
        }).ToList();
        var orderSummaries = orders.Select(order => new OrderSummaryDto
        {
            Id = order.Id,
            Status = order.Status,
            TotalAmount = order.TotalAmount,
            CreatedAt = order.CreatedAt,
            ItemCount = order.Items?.Count ?? 0
        }).ToList();
        var listingSummaries = listings.Content
            .Where(listing => listing.SellerId == user.Uuid)
            .Select(listing => new ListingSummaryDto
            {
                Id = listing.Id,
                Titre = listing.Titre,
                Categorie = listing.Categorie,
                Prix = listing.Prix,
                Etat = listing.Etat
            }).ToList();

        return new UserDashboardResponse
        {
            User = ToUserDto(user),
            Vehicles = vehicleSummaries,
            Orders = orderSummaries,
            Listings = listingSummaries,
            TotalPublishedVehicles = vehicleSummaries.Count(vehicle =>
                string.Equals(vehicle.Status, "PUBLISHED", StringComparison.OrdinalIgnoreCase)),
            TotalActiveOrders = orderSummaries.Count(order =>
                !string.Equals(order.Status, "CANCELLED", StringComparison.OrdinalIgnoreCase)),
            TotalListings = listingSummaries.Count,
            TotalVehicleValue = vehicleSummaries.Sum(vehicle => vehicle.Price ?? 0),
            TotalOrderValue = orderSummaries.Sum(order => (decimal)(order.TotalAmount ?? 0))
        };
    }

    public async Task<SellerReputationResponse> GetSellerReputationAsync(long userId)
    {
        var user = await _userRepository.GetByIdAsync(userId)
            ?? throw new ResourceNotFoundException($"User with ID '{userId}' not found.");

        var vehiclesTask = GetFromServiceAsync<List<VehicleDto>>(
            $"api/vehicles/owner/{userId}", "Vehicle");
        var ordersTask = GetFromServiceAsync<List<OrderDto>>(
            $"api/orders/buyer/{Uri.EscapeDataString(user.Uuid)}", "Order");
        await Task.WhenAll(vehiclesTask, ordersTask);
        var vehicles = await vehiclesTask;
        var orders = await ordersTask;

        var vehiclesSold = vehicles.Count(vehicle =>
            string.Equals(vehicle.VehicleStatus ?? vehicle.Status, "SOLD", StringComparison.OrdinalIgnoreCase));
        var completedOrders = orders.Count(order =>
            string.Equals(order.Status, "DELIVERED", StringComparison.OrdinalIgnoreCase) ||
            string.Equals(order.Status, "PAID", StringComparison.OrdinalIgnoreCase));
        var completedOrderValues = orders
            .Where(order =>
                string.Equals(order.Status, "DELIVERED", StringComparison.OrdinalIgnoreCase) ||
                string.Equals(order.Status, "PAID", StringComparison.OrdinalIgnoreCase))
            .Where(order => order.TotalAmount.HasValue)
            .Select(order => order.TotalAmount!.Value)
            .ToList();
        var averageOrderValue = completedOrderValues.Count == 0 ? 0 : completedOrderValues.Average();

        return new SellerReputationResponse
        {
            UserId = user.Id,
            UserUuid = user.Uuid,
            FirstName = user.FirstName,
            LastName = user.LastName,
            TotalSales = completedOrders + vehiclesSold,
            TotalVehiclesSold = vehiclesSold,
            CompletedOrders = completedOrders,
            AverageOrderValue = averageOrderValue,
            ReputationLevel = CalculateReputationLevel(completedOrders + vehiclesSold),
            Factors = new List<ReputationFactorDto>
            {
                new() { Factor = "Vehicle Sales", Weight = 0.4, Score = vehiclesSold, Description = "Vehicles sold" },
                new() { Factor = "Order Completion", Weight = 0.4, Score = completedOrders, Description = "Orders delivered or paid" },
                new() { Factor = "Average Order Value", Weight = 0.2, Score = averageOrderValue, Description = "Average completed order value" }
            }
        };
    }

    private async Task<T> GetFromServiceAsync<T>(string path, string serviceName)
    {
        using var response = await _httpClient.GetAsync(new Uri(_gatewayUri, path));
        if (response.StatusCode == HttpStatusCode.NotFound)
        {
            throw new ResourceNotFoundException($"{serviceName} could not find the requested resource.");
        }

        if (!response.IsSuccessStatusCode)
        {
            throw new RemoteServiceException(serviceName, response.StatusCode);
        }

        try
        {
            return await response.Content.ReadFromJsonAsync<T>(JsonOptions)
                ?? throw new RemoteServiceException(serviceName, HttpStatusCode.BadGateway);
        }
        catch (JsonException)
        {
            throw new RemoteServiceException(serviceName, HttpStatusCode.BadGateway);
        }
    }

    private static UserDto ToUserDto(Entities.User user)
    {
        return new UserDto
        {
            Id = user.Id,
            Uuid = user.Uuid,
            FirstName = user.FirstName,
            LastName = user.LastName,
            Email = user.Email,
            PhoneNumber = user.PhoneNumber,
            Status = user.Status,
            RoleId = user.RoleId
        };
    }

    private static string CalculateReputationLevel(int totalSales)
    {
        if (totalSales >= 20) return "TOP_SELLER";
        if (totalSales >= 10) return "TRUSTED";
        if (totalSales >= 5) return "RELIABLE";
        if (totalSales >= 1) return "NEW_SELLER";
        return "NO_SALES_YET";
    }
}
