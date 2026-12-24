using System.Net;
using System.Text.Json;
using UserNet.Exceptions;

namespace UserNet.Middleware;

public class GlobalExceptionHandler : IMiddleware
{
    private readonly ILogger<GlobalExceptionHandler> _logger;

    public GlobalExceptionHandler(ILogger<GlobalExceptionHandler> logger)
    {
        _logger = logger;
    }

    public async Task InvokeAsync(HttpContext context, RequestDelegate next)
    {
        try
        {
            await next(context);
        }
        catch (ResourceNotFoundException ex)
        {
            _logger.LogWarning(ex, "Resource not found");
            await HandleExceptionAsync(context, HttpStatusCode.NotFound, ex.Message);
        }
        catch (ResourceAlreadyExistsException ex)
        {
            _logger.LogWarning(ex, "Resource already exists");
            await HandleExceptionAsync(context, HttpStatusCode.Conflict, ex.Message);
        }
        catch (BusinessRuleViolationException ex)
        {
            _logger.LogWarning(ex, "Marketplace business rule rejected the request");
            await HandleExceptionAsync(context, HttpStatusCode.Conflict, ex.Message);
        }
        catch (RemoteServiceException ex)
        {
            _logger.LogWarning(ex, "Downstream service {ServiceName} returned {StatusCode}",
                ex.ServiceName, (int)ex.StatusCode);
            var statusCode = ex.StatusCode switch
            {
                HttpStatusCode.NotFound => HttpStatusCode.NotFound,
                HttpStatusCode.Conflict => HttpStatusCode.Conflict,
                HttpStatusCode.ServiceUnavailable => HttpStatusCode.ServiceUnavailable,
                _ => HttpStatusCode.BadGateway
            };
            await HandleExceptionAsync(context, statusCode, ex.Message);
        }
        catch (HttpRequestException ex)
        {
            _logger.LogWarning(ex, "A downstream service could not be reached");
            await HandleExceptionAsync(
                context, HttpStatusCode.ServiceUnavailable, "A downstream service is unavailable.");
        }
        catch (TaskCanceledException ex) when (!context.RequestAborted.IsCancellationRequested)
        {
            _logger.LogWarning(ex, "A downstream service request timed out");
            await HandleExceptionAsync(
                context, HttpStatusCode.ServiceUnavailable, "A downstream service timed out.");
        }
        catch (ArgumentException ex)
        {
            _logger.LogWarning(ex, "Invalid request argument");
            await HandleExceptionAsync(context, HttpStatusCode.BadRequest, ex.Message);
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "An unexpected error occurred");
            await HandleExceptionAsync(context, HttpStatusCode.InternalServerError, "An unexpected error occurred");
        }
    }

    private static async Task HandleExceptionAsync(HttpContext context, HttpStatusCode statusCode, string message)
    {
        context.Response.StatusCode = (int)statusCode;
        context.Response.ContentType = "application/json";

        var response = new
        {
            Status = (int)statusCode,
            Message = message,
            Timestamp = DateTime.UtcNow
        };

        var json = JsonSerializer.Serialize(response);
        await context.Response.WriteAsync(json);
    }
}
