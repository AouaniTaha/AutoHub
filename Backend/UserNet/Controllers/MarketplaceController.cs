using Microsoft.AspNetCore.Mvc;
using System.ComponentModel.DataAnnotations;
using UserNet.DTOs;
using UserNet.DTOs.Integration;
using UserNet.DTOs.SpringServices;
using UserNet.Services;

namespace UserNet.Controllers;

[ApiController]
[Route("api/marketplace")]
public class MarketplaceController : ControllerBase
{
    private readonly IMarketplaceService _marketplaceService;

    public MarketplaceController(IMarketplaceService marketplaceService)
    {
        _marketplaceService = marketplaceService;
    }

    [HttpGet("listings")]
    public async Task<ActionResult<ListingPageDto>> SearchListings(
        [FromQuery] string? categorie,
        [FromQuery] string? etat,
        [FromQuery] decimal? prixMax,
        [FromQuery] string? ville,
        [FromQuery, Range(0, int.MaxValue)] int page = 0,
        [FromQuery, Range(1, 100)] int size = 10,
        CancellationToken cancellationToken = default)
    {
        var result = await _marketplaceService.SearchListingsAsync(
            categorie, etat, prixMax, ville, page, size, cancellationToken);
        return Ok(result);
    }

    [HttpPost("users/{userId:long}/vehicles")]
    public async Task<ActionResult<VehicleDto>> CreateVehicle(
        long userId, [FromBody] CreateVehicleRequest request, CancellationToken cancellationToken)
    {
        var vehicle = await _marketplaceService.CreateVehicleAsync(userId, request, cancellationToken);
        return StatusCode(StatusCodes.Status201Created, vehicle);
    }

    [HttpPost("users/{userId:long}/listings")]
    public async Task<ActionResult<ListingDto>> CreateListing(
        long userId, [FromBody] CreateListingRequest request, CancellationToken cancellationToken)
    {
        var listing = await _marketplaceService.CreateListingAsync(userId, request, cancellationToken);
        return StatusCode(StatusCodes.Status201Created, listing);
    }

    [HttpGet("users/{userId:long}/cart")]
    public async Task<ActionResult<CartResponse>> GetCart(
        long userId, CancellationToken cancellationToken)
    {
        return Ok(await _marketplaceService.GetCartAsync(userId, cancellationToken));
    }

    [HttpPost("users/{userId:long}/cart/items")]
    public async Task<ActionResult<CartResponse>> AddToCart(
        long userId, [FromBody] AddCartItemRequest request, CancellationToken cancellationToken)
    {
        return Ok(await _marketplaceService.AddToCartAsync(userId, request, cancellationToken));
    }

    [HttpPut("users/{userId:long}/cart/items/{listingId:long}")]
    public async Task<ActionResult<CartResponse>> UpdateCartItem(
        long userId, long listingId, [FromBody] UpdateCartItemRequest request,
        CancellationToken cancellationToken)
    {
        return Ok(await _marketplaceService.UpdateCartItemAsync(
            userId, listingId, request.Quantity, cancellationToken));
    }

    [HttpDelete("users/{userId:long}/cart/items/{listingId:long}")]
    public async Task<ActionResult<CartResponse>> RemoveCartItem(
        long userId, long listingId, CancellationToken cancellationToken)
    {
        return Ok(await _marketplaceService.RemoveCartItemAsync(userId, listingId, cancellationToken));
    }

    [HttpPost("users/{userId:long}/cart/checkout")]
    public async Task<ActionResult<OrderDto>> Checkout(
        long userId, CancellationToken cancellationToken)
    {
        var order = await _marketplaceService.CheckoutAsync(userId, cancellationToken);
        return StatusCode(StatusCodes.Status201Created, order);
    }
}
