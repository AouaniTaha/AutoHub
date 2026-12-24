using UserNet.Repositories;

namespace UserNet.Services;

public class NotificationService : INotificationService
{
    private readonly IAuditLogRepository _auditLogRepository;

    public NotificationService(IAuditLogRepository auditLogRepository)
    {
        _auditLogRepository = auditLogRepository;
    }

    public async Task SendNotificationAsync(string eventType, string message, string? userId = null)
    {
        // Log the notification as an audit entry
        var auditLog = new Entities.AuditLog
        {
            EventType = eventType,
            SourceService = "UserNet",
            Action = "NOTIFICATION_SENT",
            Payload = message,
            UserId = userId,
            CorrelationId = Guid.NewGuid().ToString()
        };

        await _auditLogRepository.AddAsync(auditLog);

        // In a real implementation, this would send email/SMS/push notification
        // For now, we just log it
        Console.WriteLine($"[NOTIFICATION] {eventType}: {message} for user {userId}");
    }
}
