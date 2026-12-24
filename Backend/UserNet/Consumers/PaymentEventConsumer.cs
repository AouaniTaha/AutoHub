using MassTransit;
using UserNet.Repositories;
using UserNet.Services;

namespace UserNet.Consumers;

public class PaymentEventConsumer : IConsumer<PaymentCompletedEvent>, IConsumer<PaymentFailedEvent>
{
    private readonly INotificationService _notificationService;
    private readonly IAuditLogRepository _auditLogRepository;

    public PaymentEventConsumer(INotificationService notificationService, IAuditLogRepository auditLogRepository)
    {
        _notificationService = notificationService;
        _auditLogRepository = auditLogRepository;
    }

    public async Task Consume(ConsumeContext<PaymentCompletedEvent> context)
    {
        var @event = context.Message;

        // Log the event
        await _auditLogRepository.AddAsync(new Entities.AuditLog
        {
            EventType = "payment.completed",
            SourceService = "Payment",
            EntityId = @event.VehicleId.ToString(),
            EntityType = "Vehicle",
            Action = "PAYMENT_COMPLETED",
            Payload = $"Payment completed for vehicle {@event.VehicleId}, new owner: {@event.NewOwnerId}",
            CorrelationId = @event.EventId.ToString()
        });

        // Send notification
        await _notificationService.SendNotificationAsync(
            "PAYMENT_COMPLETED",
            $"Payment completed for vehicle {@event.VehicleId}. New owner: {@event.NewOwnerId}",
            @event.NewOwnerId?.ToString()
        );
    }

    public async Task Consume(ConsumeContext<PaymentFailedEvent> context)
    {
        var @event = context.Message;

        // Log the event
        await _auditLogRepository.AddAsync(new Entities.AuditLog
        {
            EventType = "payment.failed",
            SourceService = "Payment",
            EntityId = @event.VehicleId.ToString(),
            EntityType = "Vehicle",
            Action = "PAYMENT_FAILED",
            Payload = $"Payment failed for vehicle {@event.VehicleId}",
            CorrelationId = @event.EventId.ToString()
        });

        // Send notification
        await _notificationService.SendNotificationAsync(
            "PAYMENT_FAILED",
            $"Payment failed for vehicle {@event.VehicleId}",
            @event.BuyerId?.ToString()
        );
    }
}

public record PaymentCompletedEvent(Guid EventId, long VehicleId, long? NewOwnerId, long? BuyerId, double Amount, DateTime Timestamp);
public record PaymentFailedEvent(Guid EventId, long VehicleId, long? BuyerId, string? Reason, DateTime Timestamp);
