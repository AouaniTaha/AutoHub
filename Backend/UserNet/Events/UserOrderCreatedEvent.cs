namespace UserNet.Events;

public record UserOrderCreatedEvent(
    Guid EventId,
    long UserId,
    long OrderId,
    decimal TotalAmount,
    DateTime Timestamp);
