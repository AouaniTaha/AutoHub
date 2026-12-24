using UserNet.Events;

namespace UserNet.Services;

public interface IUserEventPublisher
{
    Task PublishCatalogItemCreatedAsync(UserCatalogItemCreatedEvent message, CancellationToken cancellationToken);
    Task PublishOrderCreatedAsync(UserOrderCreatedEvent message, CancellationToken cancellationToken);
}
