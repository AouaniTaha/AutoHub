namespace UserNet.DTOs.SpringServices;

public class ListingDto
{
    public long Id { get; set; }
    public string? Titre { get; set; }
    public string? Categorie { get; set; }
    public string? Etat { get; set; }
    public string? Type { get; set; }
    public decimal? Prix { get; set; }
    public int? Ville { get; set; }
    public int? Stock { get; set; }
    public int? StockReserve { get; set; }
    public string? SellerId { get; set; }
    public string? Ville { get; set; }
}
