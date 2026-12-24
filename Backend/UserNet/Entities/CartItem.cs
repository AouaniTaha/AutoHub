using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace UserNet.Entities;

public class CartItem
{
    public long UserId { get; set; }

    public long ListingId { get; set; }

    [Required]
    [MaxLength(255)]
    public string TitleSnapshot { get; set; } = string.Empty;

    [Required]
    [MaxLength(100)]
    public string SellerId { get; set; } = string.Empty;

    [Column(TypeName = "decimal(12,2)")]
    public decimal UnitPrice { get; set; }

    [Range(1, int.MaxValue)]
    public int Quantity { get; set; }

    public DateTime AddedAt { get; set; } = DateTime.UtcNow;

    public User User { get; set; } = null!;
}
