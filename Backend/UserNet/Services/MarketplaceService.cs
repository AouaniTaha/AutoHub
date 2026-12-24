using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using UserNet.Data;
using UserNet.DTOs;
using UserNet.DTOs.Integration;
using UserNet.DTOs.SpringServices;
using UserNet.Entities;
using UserNet.Events;
using UserNet.Exceptions;
using UserNet.Repositories;

namespace UserNet.Services;

public class MarketplaceService : IMarketplaceService
{
    private static readonly JsonSerializerOptions JsonOptions = new(JsonSerializerDefaults.Web);
    private readonly HttpClient _httpClient;
    private readonly AppDbContext _dbContext;
    private readonly IUserRepository _userRepository;
    private readonly IUserEventPublisher _eventPublisher;
    private readonly Uri _gatewayUri;

    public MarketplaceService(
        HttpClient httpClient,
        AppDbContext dbContext,
        IUserRepository userRepository,
        IUserEventPublisher eventPublisher,
        IConfiguration configuration)
    {
        _httpClient = httpClient;
        _dbContext = dbContext;
        _userRepository = userRepository;
        _eventPublisher = eventPublisher;
        var gatewayUrl = configuration["Gateway:Url"];
        if (!Uri.TryCreate(gatewayUrl, UriKind.Absolute, out var gatewayUri))
        {
            throw new InvalidOperationException("Gateway:Url must be configured as an absolute URL.");
        }

        _gatewayUri = new Uri(gatewayUri.ToString().TrimEnd('/') + "/");
    }

    public async Task<ListingPageDto> SearchListingsAsync(
        string? categorie, string? etat, decimal? prixMax, string? ville,
        int page, int size, CancellationToken cancellationToken)
    {
        var query = new Dictionary<string, string?>
        {
            ["categorie"] = categorie,
            ["etat"] = etat,
            ["prixMax"] = prixMax?.ToString(System.Globalization.CultureInfo.InvariantCulture),
            ["ville"] = ville,
            ["page"] = page.ToString(),
            ["size"] = size.ToString()
        };
        var url = BuildUrl("api/listings", query);
        var listings = await GetJsonAsync<ListingPageDto>(url, "Listings", cancellationToken);
        listings.Content = listings.Content
            .Where(item => !item.Stock.HasValue || item.Stock.Value - (item.StockReserve ?? 0) > 0)
            .ToList();
        return listings;
    }

    public async Task<VehicleDto> CreateVehicleAsync(
        long userId, CreateVehicleRequest request, CancellationToken cancellationToken)
    {
        var user = await RequireUserAsync(userId);
        var vehicle = new
        {
            request.Vin,
            request.LicensePlate,
            request.Mileage,
            request.Price,
            request.Color,
            Available = true,
            OwnerId = userId,
            OwnerUuid = user.Uuid,
            request.ModelId
        };
        var created = await PostJsonAsync<VehicleDto>(
            "api/vehicles", vehicle, "Vehicle", cancellationToken);

        await _eventPublisher.PublishCatalogItemCreatedAsync(
            new UserCatalogItemCreatedEvent(Guid.NewGuid(), userId, "VEHICLE", created.Id, DateTime.UtcNow),
            cancellationToken);
        return created;
    }

    public async Task<ListingDto> CreateListingAsync(
        long userId, CreateListingRequest request, CancellationToken cancellationToken)
    {
        var user = await RequireUserAsync(userId);
        var listing = new
        {
            SellerId = user.Uuid,
            request.Titre,
            request.Categorie,
            request.Etat,
            request.Type,
            request.Prix,
            request.Stock,
            StockReserve = 0,
            request.Ville
        };
        var created = await PostJsonAsync<ListingDto>(
            "api/listings", listing, "Listings", cancellationToken);

        await _eventPublisher.PublishCatalogItemCreatedAsync(
            new UserCatalogItemCreatedEvent(Guid.NewGuid(), userId, "LISTING", created.Id, DateTime.UtcNow),
            cancellationToken);
        return created;
    }

    public async Task<CartResponse> GetCartAsync(long userId, CancellationToken cancellationToken)
    {
        await RequireUserAsync(userId);
        var items = await _dbContext.CartItems
            .AsNoTracking()
            .Where(item => item.UserId == userId)
            .OrderBy(item => item.AddedAt)
            .ToListAsync(cancellationToken);
        return ToCartResponse(userId, items);
    }

    public async Task<CartResponse> AddToCartAsync(
        long userId, AddCartItemRequest request, CancellationToken cancellationToken)
    {
        var user = await RequireUserAsync(userId);
        var listing = await GetListingAsync(request.ListingId, cancellationToken);
        ValidateListingForPurchase(user.Uuid, listing, request.Quantity);

        var item = await _dbContext.CartItems.FindAsync(
            new object[] { userId, request.ListingId }, cancellationToken);
        var resultingQuantity = request.Quantity + (item?.Quantity ?? 0);
        ValidateListingForPurchase(user.Uuid, listing, resultingQuantity);

        if (item == null)
        {
            item = new CartItem { UserId = userId, ListingId = request.ListingId };
            _dbContext.CartItems.Add(item);
        }

        UpdateCartSnapshot(item, listing, resultingQuantity);
        await _dbContext.SaveChangesAsync(cancellationToken);
        return await GetCartAsync(userId, cancellationToken);
    }

    public async Task<CartResponse> UpdateCartItemAsync(
        long userId, long listingId, int quantity, CancellationToken cancellationToken)
    {
        var user = await RequireUserAsync(userId);
        var item = await FindCartItemAsync(userId, listingId, cancellationToken);
        var listing = await GetListingAsync(listingId, cancellationToken);
        ValidateListingForPurchase(user.Uuid, listing, quantity);
        UpdateCartSnapshot(item, listing, quantity);
        await _dbContext.SaveChangesAsync(cancellationToken);
        return await GetCartAsync(userId, cancellationToken);
    }

    public async Task<CartResponse> RemoveCartItemAsync(
        long userId, long listingId, CancellationToken cancellationToken)
    {
        await RequireUserAsync(userId);
        var item = await FindCartItemAsync(userId, listingId, cancellationToken);
        _dbContext.CartItems.Remove(item);
        await _dbContext.SaveChangesAsync(cancellationToken);
        return await GetCartAsync(userId, cancellationToken);
    }

    public async Task<OrderDto> CheckoutAsync(long userId, CancellationToken cancellationToken)
    {
        var user = await RequireUserAsync(userId);
        var cartItems = await _dbContext.CartItems
            .Where(item => item.UserId == userId)
            .OrderBy(item => item.ListingId)
            .ToListAsync(cancellationToken);
        if (cartItems.Count == 0)
        {
            throw new BusinessRuleViolationException("The cart is empty.");
        }

        var orderItems = new List<CreateOrderItemRequest>(cartItems.Count);
        foreach (var cartItem in cartItems)
        {
            var listing = await GetListingAsync(cartItem.ListingId, cancellationToken);
            ValidateListingForPurchase(user.Uuid, listing, cartItem.Quantity);
            if (string.IsNullOrWhiteSpace(listing.SellerId) ||
                string.IsNullOrWhiteSpace(listing.Titre) ||
                listing.Prix is null)
            {
                throw new RemoteServiceException("Listings", HttpStatusCode.BadGateway);
            }

            orderItems.Add(new CreateOrderItemRequest(
                listing.Id,
                listing.Titre,
                listing.SellerId,
                listing.Prix.Value,
                cartItem.Quantity,
                null));
        }

        var order = await PostJsonAsync<OrderDto>(
            "api/orders",
            new CreateOrderRequest(user.Uuid, orderItems),
            "Order",
            cancellationToken);

        _dbContext.CartItems.RemoveRange(cartItems);
        await _dbContext.SaveChangesAsync(cancellationToken);

        var total = order.TotalAmount.HasValue
            ? (decimal)order.TotalAmount.Value
            : orderItems.Sum(item => item.UnitPrice * item.Quantity);
        await _eventPublisher.PublishOrderCreatedAsync(
            new UserOrderCreatedEvent(Guid.NewGuid(), userId, order.Id, total, DateTime.UtcNow),
            cancellationToken);
        return order;
    }

    private async Task<User> RequireUserAsync(long userId)
    {
        return await _userRepository.GetByIdAsync(userId)
            ?? throw new ResourceNotFoundException($"User with ID '{userId}' not found.");
    }

    private async Task<CartItem> FindCartItemAsync(
        long userId, long listingId, CancellationToken cancellationToken)
    {
        return await _dbContext.CartItems.FindAsync(new object[] { userId, listingId }, cancellationToken)
            ?? throw new ResourceNotFoundException($"Listing '{listingId}' is not in user '{userId}' cart.");
    }

    private async Task<ListingDto> GetListingAsync(long listingId, CancellationToken cancellationToken)
    {
        return await GetJsonAsync<ListingDto>(
            BuildUrl($"api/listings/{listingId}"), "Listings", cancellationToken);
    }

    private static void ValidateListingForPurchase(string userUuid, ListingDto listing, int quantity)
    {
        if (string.Equals(listing.SellerId, userUuid, StringComparison.Ordinal))
        {
            throw new BusinessRuleViolationException("A seller cannot add their own listing to the cart.");
        }

        if (listing.Prix is null || listing.Prix <= 0 ||
            listing.Stock is null || listing.Stock.Value - (listing.StockReserve ?? 0) < quantity)
        {
            throw new BusinessRuleViolationException(
                $"Listing '{listing.Id}' does not have enough available stock.");
        }
    }

    private static void UpdateCartSnapshot(CartItem item, ListingDto listing, int quantity)
    {
        item.TitleSnapshot = listing.Titre ?? throw new RemoteServiceException("Listings", HttpStatusCode.BadGateway);
        item.SellerId = listing.SellerId ?? throw new RemoteServiceException("Listings", HttpStatusCode.BadGateway);
        item.UnitPrice = listing.Prix ?? throw new RemoteServiceException("Listings", HttpStatusCode.BadGateway);
        item.Quantity = quantity;
    }

    private async Task<T> GetJsonAsync<T>(string url, string serviceName, CancellationToken cancellationToken)
    {
        using var response = await _httpClient.GetAsync(url, cancellationToken);
        return await ReadJsonResponseAsync<T>(response, serviceName, cancellationToken);
    }

    private async Task<T> PostJsonAsync<T>(
        string path, object payload, string serviceName, CancellationToken cancellationToken)
    {
        using var response = await _httpClient.PostAsJsonAsync(
            BuildUrl(path), payload, JsonOptions, cancellationToken);
        return await ReadJsonResponseAsync<T>(response, serviceName, cancellationToken);
    }

    private static async Task<T> ReadJsonResponseAsync<T>(
        HttpResponseMessage response, string serviceName, CancellationToken cancellationToken)
    {
        if (response.StatusCode == HttpStatusCode.NotFound)
        {
            throw new ResourceNotFoundException($"{serviceName} could not find the requested resource.");
        }

        if (response.StatusCode == HttpStatusCode.Conflict)
        {
            throw new BusinessRuleViolationException($"{serviceName} rejected the operation because of a conflict.");
        }

        if (response.StatusCode == HttpStatusCode.ServiceUnavailable)
        {
            throw new RemoteServiceException(serviceName, response.StatusCode);
        }

        if (!response.IsSuccessStatusCode)
        {
            throw new RemoteServiceException(serviceName, response.StatusCode);
        }

        try
        {
            return await response.Content.ReadFromJsonAsync<T>(JsonOptions, cancellationToken)
                ?? throw new RemoteServiceException(serviceName, HttpStatusCode.BadGateway);
        }
        catch (JsonException)
        {
            throw new RemoteServiceException(serviceName, HttpStatusCode.BadGateway);
        }
    }

    private string BuildUrl(string path, IReadOnlyDictionary<string, string?>? query = null)
    {
        var uri = new Uri(_gatewayUri, path);
        if (query == null)
        {
            return uri.ToString();
        }

        var parameters = query
            .Where(pair => !string.IsNullOrWhiteSpace(pair.Value))
            .Select(pair => $"{Uri.EscapeDataString(pair.Key)}={Uri.EscapeDataString(pair.Value!)}");
        var queryString = string.Join("&", parameters);
        return queryString.Length == 0 ? uri.ToString() : $"{uri}?{queryString}";
    }

    private static CartResponse ToCartResponse(long userId, IReadOnlyCollection<CartItem> items)
    {
        var lines = items.Select(item => new CartLineDto
        {
            ListingId = item.ListingId,
            Title = item.TitleSnapshot,
            SellerId = item.SellerId,
            UnitPrice = item.UnitPrice,
            Quantity = item.Quantity
        }).ToList();
        return new CartResponse
        {
            UserId = userId,
            Items = lines,
            Total = lines.Sum(line => line.Subtotal)
        };
    }
}
