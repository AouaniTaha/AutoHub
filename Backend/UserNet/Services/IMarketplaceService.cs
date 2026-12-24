using UserNet.DTOs;
using UserNet.DTOs.Integration;
using UserNet.DTOs.SpringServices;

namespace UserNet.Services;

public interface IMarketplaceService
{
    Task<ListingPageDto> SearchListingsAsync(
        string? categorie, string? etat, decimal? prixMax, string? ville,
        int page, int size, CancellationToken cancellationToken);

    Task<VehicleDto> CreateVehicleAsync(
        long userId, CreateVehicleRequest request, CancellationToken cancellationToken);

    Task<ListingDto> CreateListingAsync(
        long userId, CreateListingRequest request, CancellationToken cancellationToken);

    Task<CartResponse> GetCartAsync(long userId, CancellationToken cancellationToken);
    Task<CartResponse> AddToCartAsync(
        long userId, AddCartItemRequest request, CancellationToken cancellationToken);
    Task<CartResponse> UpdateCartItemAsync(
        long userId, long listingId, int quantity, CancellationToken cancellationToken);
    Task<CartResponse> RemoveCartItemAsync(
        long userId, long listingId, CancellationToken cancellationToken);
    Task<OrderDto> CheckoutAsync(long userId, CancellationToken cancellationToken);
}
