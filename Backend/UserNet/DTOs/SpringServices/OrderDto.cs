namespace UserNet.DTOs.SpringServices;

public class OrderDto
{
    public long Id { get; set; }
    public string? BuyerId { get; set; }
    public double? TotalAmount { get; set; }
    public string? Status { get; set; }
    public string? CreatedAt { get; set; }
    public List<OrderItemDto>? Items { get; set; }
}

public class OrderItemDto
{
    public long Id { get; set; }
    public long? ListingId { get; set; }
    public string? TitleSnapshot { get; set; }
    public string? SellerId { get; set; }
    public double? UnitPrice { get; set; }
    public int? Quantity { get; set; }
    public string? ReservationId { get; set; }
}
