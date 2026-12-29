using Steeltoe.Discovery.Client;
using UserNet.Data;
using UserNet.Entities;
using UserNet.Mappings;
using UserNet.Repositories;
using UserNet.Services;
using Microsoft.EntityFrameworkCore;
using MassTransit;
using UserNet.Events;
using UserNet.Middleware;

var builder = WebApplication.CreateBuilder(args);

// Add services to the container
builder.Services.AddControllers();
builder.Services.AddEndpointsApiExplorer();
builder.Services.AddSwaggerGen();
builder.Services.AddAuthorization();
builder.Services.AddHttpContextAccessor();
builder.Services.AddTransient<BearerTokenPropagationHandler>();

// Database
var connectionString = builder.Configuration.GetConnectionString("DefaultConnection")
    ?? throw new InvalidOperationException("ConnectionStrings:DefaultConnection is required.");
builder.Services.AddDbContext<AppDbContext>(options =>
    options.UseMySql(connectionString, ServerVersion.AutoDetect(connectionString)));

// Eureka Discovery
builder.Services.AddDiscoveryClient(builder.Configuration);

// HttpClient for Spring service communication (propagating incoming Bearer JWT)
builder.Services.AddHttpClient<ISpringIntegrationService, SpringIntegrationService>()
    .AddHttpMessageHandler<BearerTokenPropagationHandler>();
builder.Services.AddHttpClient<IMarketplaceService, MarketplaceService>()
    .AddHttpMessageHandler<BearerTokenPropagationHandler>();

// MassTransit for RabbitMQ
builder.Services.AddMassTransit(x =>
{
    x.AddConsumer<UserNet.Consumers.VehicleEventConsumer>();
    x.AddConsumer<UserNet.Consumers.PaymentEventConsumer>();

    x.UsingRabbitMq((context, cfg) =>
    {
        var rabbitPort = ushort.TryParse(builder.Configuration["RabbitMQ:Port"], out var configuredPort)
            ? configuredPort
            : (ushort)5672;
        cfg.Host(
            builder.Configuration["RabbitMQ:Host"] ?? "localhost",
            rabbitPort,
            builder.Configuration["RabbitMQ:VirtualHost"] ?? "/",
            host =>
            {
                host.Username(builder.Configuration["RabbitMQ:Username"] ?? "guest");
                host.Password(builder.Configuration["RabbitMQ:Password"] ?? "guest");
            });

        cfg.Message<UserCatalogItemCreatedEvent>(message => message.SetEntityName("autohub.events"));
        cfg.Message<UserOrderCreatedEvent>(message => message.SetEntityName("autohub.events"));
        cfg.Publish<UserCatalogItemCreatedEvent>(publish => publish.ExchangeType = "topic");
        cfg.Publish<UserOrderCreatedEvent>(publish => publish.ExchangeType = "topic");
        cfg.UseRawJsonSerializer();
        cfg.UseRawJsonDeserializer(RawSerializerOptions.All, isDefault: true);

        cfg.ReceiveEndpoint("usernet-vehicle-events", endpoint =>
        {
            endpoint.ConfigureConsumeTopology = false;
            endpoint.Bind("autohub.events", binding =>
            {
                binding.ExchangeType = "topic";
                binding.RoutingKey = "vehicle.status.changed";
            });
            endpoint.ConfigureConsumer<UserNet.Consumers.VehicleEventConsumer>(context);
        });

        cfg.ReceiveEndpoint("usernet-payment-events", endpoint =>
        {
            endpoint.ConfigureConsumeTopology = false;
            endpoint.Bind("autohub.events", binding =>
            {
                binding.ExchangeType = "topic";
                binding.RoutingKey = "payment.completed";
            });
            endpoint.Bind("autohub.events", binding =>
            {
                binding.ExchangeType = "topic";
                binding.RoutingKey = "payment.failed";
            });
            endpoint.ConfigureConsumer<UserNet.Consumers.PaymentEventConsumer>(context);
        });
    });
});

// AutoMapper
builder.Services.AddAutoMapper(typeof(MappingProfile));
builder.Services.AddSingleton<IMapper, AutoMapperAdapter>();

// Repositories
builder.Services.AddScoped<IUserRepository, UserRepository>();
builder.Services.AddScoped<IRoleRepository, RoleRepository>();
builder.Services.AddScoped<IAuditLogRepository, AuditLogRepository>();

// Services
builder.Services.AddScoped<IUserService, UserService>();
builder.Services.AddScoped<IRoleService, RoleService>();
builder.Services.AddScoped<INotificationService, NotificationService>();
builder.Services.AddScoped<IUserEventPublisher, UserEventPublisher>();

// CORS
builder.Services.AddCors(options =>
{
    options.AddPolicy("AllowAll", policy =>
    {
        policy.AllowAnyOrigin()
              .AllowAnyMethod()
              .AllowAnyHeader();
    });
});

// Custom Exception Handler Middleware
builder.Services.AddScoped<GlobalExceptionHandler>();

var app = builder.Build();

using (var scope = app.Services.CreateScope())
{
    var dbContext = scope.ServiceProvider.GetRequiredService<AppDbContext>();
    await dbContext.Database.EnsureCreatedAsync();

    var connection = dbContext.Database.GetDbConnection();
    await dbContext.Database.OpenConnectionAsync();
    await using var command = connection.CreateCommand();
    command.CommandText = """
        SELECT COUNT(*)
        FROM INFORMATION_SCHEMA.COLUMNS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Users' AND COLUMN_NAME = 'Uuid'
        """;
    var uuidColumnExists = Convert.ToInt32(await command.ExecuteScalarAsync()) > 0;
    if (!uuidColumnExists)
    {
        await dbContext.Database.ExecuteSqlRawAsync("ALTER TABLE Users ADD COLUMN Uuid CHAR(36) NULL");
        await dbContext.Database.ExecuteSqlRawAsync(
            "UPDATE Users SET Uuid = UUID() WHERE Uuid IS NULL OR Uuid = ''");
        await dbContext.Database.ExecuteSqlRawAsync(
            "ALTER TABLE Users MODIFY COLUMN Uuid CHAR(36) NOT NULL");
    }

    command.CommandText = """
        SELECT COUNT(*)
        FROM INFORMATION_SCHEMA.STATISTICS
        WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Users' AND INDEX_NAME = 'IX_Users_Uuid'
        """;
    var uuidIndexExists = Convert.ToInt32(await command.ExecuteScalarAsync()) > 0;
    if (!uuidIndexExists)
    {
        await dbContext.Database.ExecuteSqlRawAsync(
            "CREATE UNIQUE INDEX IX_Users_Uuid ON Users (Uuid)");
    }

    await dbContext.Database.ExecuteSqlRawAsync(
        """
        CREATE TABLE IF NOT EXISTS CartItems (
            UserId BIGINT NOT NULL,
            ListingId BIGINT NOT NULL,
            TitleSnapshot VARCHAR(255) NOT NULL,
            SellerId VARCHAR(100) NOT NULL,
            UnitPrice DECIMAL(12,2) NOT NULL,
            Quantity INT NOT NULL,
            AddedAt DATETIME(6) NOT NULL,
            PRIMARY KEY (UserId, ListingId),
            CONSTRAINT FK_CartItems_Users_UserId
                FOREIGN KEY (UserId) REFERENCES Users (Id) ON DELETE CASCADE
        )
        """);

    if (!await dbContext.Roles.AnyAsync())
    {
        dbContext.Roles.AddRange(
            new Role { Name = "ADMIN", Description = "Platform administrator" },
            new Role { Name = "BUYER", Description = "Marketplace buyer" },
            new Role { Name = "SELLER", Description = "Marketplace seller" },
            new Role { Name = "GARAGE", Description = "Garage owner" },
            new Role { Name = "USER", Description = "Standard user" }
        );
        await dbContext.SaveChangesAsync();
    }
}

// Custom Exception Handler Middleware
app.UseMiddleware<GlobalExceptionHandler>();

// Enable Swagger in all environments so Gateway Swagger UI can always fetch /swagger/v1/swagger.json
app.UseSwagger();
app.UseSwaggerUI();

app.UseCors("AllowAll");
app.UseAuthorization();
app.MapGet("/health", () => Results.Ok(new { status = "UP", service = "USERNET" }));
app.MapControllers();

app.Run();
