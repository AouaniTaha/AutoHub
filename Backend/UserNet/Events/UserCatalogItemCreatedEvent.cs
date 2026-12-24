namespace UserNet.Events;

public record UserCatalogItemCreatedEvent(
    Guid EventId,
    long UserId,
    string ItemType,
    long ItemId,
    DateTime Timestamp);
