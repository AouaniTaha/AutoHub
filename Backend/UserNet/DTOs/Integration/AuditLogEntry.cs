namespace UserNet.DTOs.Integration;

public class AuditLogEntry
{
    public long Id { get; set; }
    public string? EventType { get; set; }
    public string? SourceService { get; set; }
    public string? EntityId { get; set; }
    public string? EntityType { get; set; }
    public string? Action { get; set; }
    public string? Payload { get; set; }
    public DateTime Timestamp { get; set; }
    public string? UserId { get; set; }
    public string? IpAddress { get; set; }
    public string? CorrelationId { get; set; }
}

public class CreateAuditLogDto
{
    public string? EventType { get; set; }
    public string? SourceService { get; set; }
    public string? EntityId { get; set; }
    public string? EntityType { get; set; }
    public string? Action { get; set; }
    public string? Payload { get; set; }
    public string? UserId { get; set; }
    public string? CorrelationId { get; set; }
}
