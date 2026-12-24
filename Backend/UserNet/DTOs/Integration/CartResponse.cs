namespace UserNet.DTOs.Integration;

public class CartResponse
{
    public long UserId { get; set; }
    public List<CartLineDto> Items { get; set; } = new();
    public decimal Total { get; set; }
}

public class CartLineDto
{
    public long ListingId { get; set; }
    public string Title { get; set; } = string.Empty;
    public string SellerId { get; set; } = string.Empty;
    public decimal UnitPrice { get; set; }
    public int Quantity { get; set; }
    public decimal Subtotal => UnitPrice * Quantity;
}
