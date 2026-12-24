using MassTransit;
using UserNet.Repositories;
using UserNet.Services;

namespace UserNet.Consumers;

public class VehicleEventConsumer : IConsumer<VehicleStatusChangedEvent>
{
    private readonly INotificationService _notificationService;
    private readonly IAuditLogRepository _auditLogRepository;

    public VehicleEventConsumer(INotificationService notificationService, IAuditLogRepository auditLogRepository)
    {
        _notificationService = notificationService;
        _auditLogRepository = auditLogRepository;
    }

    public async Task Consume(ConsumeContext<VehicleStatusChangedEvent> context)
    {
        var @event = context.Message;

        // Log the event
        await _auditLogRepository.AddAsync(new Entities.AuditLog
        {
            EventType = "vehicle.status.changed",
            SourceService = "Vehicle",
            EntityId = @event.VehicleId.ToString(),
            EntityType = "Vehicle",
            Action = "STATUS_CHANGE",
            Payload = $"Status changed from {@event.PreviousStatus} to {@event.Status}",
            CorrelationId = @event.EventId.ToString()
        });

        // Send notification based on status
        if (@event.Status == "SOLD")
        {
            await _notificationService.SendNotificationAsync(
                "VEHICLE_SOLD",
                $"Vehicle {@event.VehicleId} has been sold!",
                @event.OwnerId?.ToString()
            );
        }
        else if (@event.Status == "RESERVED")
        {
            await _notificationService.SendNotificationAsync(
                "VEHICLE_RESERVED",
                $"Vehicle {@event.VehicleId} has been reserved!",
                @event.OwnerId?.ToString()
            );
        }
    }
}

public record VehicleStatusChangedEvent(
    Guid EventId,
    long VehicleId,
    long? OwnerId,
    string PreviousStatus,
    string Status,
    DateTime ChangedAt);
