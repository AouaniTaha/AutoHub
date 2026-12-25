using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace UserNet.Entities;

[Table("audit_logs")]
public class AuditLog
{
    [System.ComponentModel.DataAnnotations.Key]
    [Column]
    public long Id { get; set; }

    [Column]
    [MaxLength(100)]
    public string? EventType { get; set; }

    [Column]
    [MaxLength(50)]
    public string? SourceService { get; set; }

    [Column]
    [MaxLength(100)]
    public string? EntityId { get; set; }

    [Column]
    [MaxLength(50)]
    public string? EntityType { get; set; }

    [Column]
    [MaxLength(50)]
    public string? Action { get; set; }

    [Column(TypeName = "TEXT")]
    public string? Payload { get; set; }

    [Column]
    public DateTime Timestamp { get; set; } = DateTime.UtcNow;

    [Column]
    [MaxLength(100)]
    public string? UserId { get; set; }

    [Column]
    [MaxLength(50)]
    public string? IpAddress { get; set; }

    [Column]
    [MaxLength(100)]
    public string? CorrelationId { get; set; }
}
