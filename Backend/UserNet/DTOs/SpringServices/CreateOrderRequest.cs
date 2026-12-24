namespace UserNet.DTOs.SpringServices;

public record CreateOrderRequest(string BuyerId, IReadOnlyList<CreateOrderItemRequest> Items);

public record CreateOrderItemRequest(
    long ListingId,
    string TitleSnapshot,
    string SellerId,
    decimal UnitPrice,
    int Quantity,
    string? ReservationId);
