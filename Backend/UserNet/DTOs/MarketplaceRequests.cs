using System.ComponentModel.DataAnnotations;

namespace UserNet.DTOs;

public class AddCartItemRequest
{
    [Range(1, long.MaxValue)]
    public long ListingId { get; set; }

    [Range(1, 1000)]
    public int Quantity { get; set; }
}

public class UpdateCartItemRequest
{
    [Range(1, 1000)]
    public int Quantity { get; set; }
}

public class CreateVehicleRequest
{
    [Required]
    [MaxLength(50)]
    public string Vin { get; set; } = string.Empty;

    [Required]
    [MaxLength(20)]
    public string LicensePlate { get; set; } = string.Empty;

    [Range(1, int.MaxValue)]
    public int Mileage { get; set; }

    [Range(typeof(decimal), "0.01", "999999999")]
    public decimal Price { get; set; }

    [MaxLength(20)]
    public string? Color { get; set; }

    [Range(1, long.MaxValue)]
    public long ModelId { get; set; }
}

public class CreateListingRequest
{
    [Required]
    [MaxLength(255)]
    public string Titre { get; set; } = string.Empty;

    [Required]
    [MaxLength(100)]
    public string Categorie { get; set; } = string.Empty;

    [Required]
    [RegularExpression("^(NEUF|OCCASION|CASSE)$")]
    public string Etat { get; set; } = string.Empty;

    [Required]
    [RegularExpression("^(OEM|AFTERMARKET)$")]
    public string Type { get; set; } = string.Empty;

    [Range(typeof(decimal), "0.01", "999999999")]
    public decimal Prix { get; set; }

    [Range(0, int.MaxValue)]
    public int Stock { get; set; }

    [MaxLength(100)]
    public string? Ville { get; set; }
}
