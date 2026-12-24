namespace UserNet.Services;

public interface INotificationService
{
    // Asynchronous Feature 1: Send notification on events
    Task SendNotificationAsync(string eventType, string message, string? userId = null);
}
