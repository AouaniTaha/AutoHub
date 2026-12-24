using MassTransit;
using UserNet.Events;

namespace UserNet.Services;

public class UserEventPublisher : IUserEventPublisher
{
    private readonly IPublishEndpoint _publishEndpoint;

    public UserEventPublisher(IPublishEndpoint publishEndpoint)
    {
        _publishEndpoint = publishEndpoint;
    }

    public Task PublishCatalogItemCreatedAsync(
        UserCatalogItemCreatedEvent message,
        CancellationToken cancellationToken)
    {
        return _publishEndpoint.Publish(
            message,
            context => context.SetRoutingKey("user.catalog.item.created"),
            cancellationToken);
    }

    public Task PublishOrderCreatedAsync(
        UserOrderCreatedEvent message,
        CancellationToken cancellationToken)
    {
        return _publishEndpoint.Publish(
            message,
            context => context.SetRoutingKey("user.order.created"),
            cancellationToken);
    }
}
