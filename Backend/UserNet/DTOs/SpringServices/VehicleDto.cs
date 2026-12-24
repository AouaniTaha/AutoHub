namespace UserNet.DTOs.SpringServices;

public class VehicleDto
{
    public long Id { get; set; }
    public string? Vin { get; set; }
    public string? LicensePlate { get; set; }
    public int Mileage { get; set; }
    public string? Description { get; set; }
    public decimal Price { get; set; }
    public string? Color { get; set; }
    public string? Status { get; set; }
    public bool Available { get; set; }
    public long? OwnerId { get; set; }
    public string? OwnerUuid { get; set; }
    public long? ModelId { get; set; }
    public string? Brand { get; set; }
    public string? Model { get; set; }
    public string? VehicleStatus { get; set; }
    public long? ReservedBy { get; set; }
    public DateTime? ReservationExpiresAt { get; set; }
    public string? InspectionStatus { get; set; }
    public DateTime? SoldAt { get; set; }
}
