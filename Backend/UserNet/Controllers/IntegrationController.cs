using Microsoft.AspNetCore.Mvc;
using UserNet.DTOs.Integration;
using UserNet.Repositories;
using UserNet.Services;

namespace UserNet.Controllers;

[ApiController]
[Route("api/[controller]")]
public class IntegrationController : ControllerBase
{
    private readonly ISpringIntegrationService _springIntegrationService;
    private readonly IAuditLogRepository _auditLogRepository;

    public IntegrationController(ISpringIntegrationService springIntegrationService, IAuditLogRepository auditLogRepository)
    {
        _springIntegrationService = springIntegrationService;
        _auditLogRepository = auditLogRepository;
    }

    // Synchronous Feature 1: User Dashboard Aggregator
    [HttpGet("dashboard/{userId}")]
    public async Task<ActionResult<UserDashboardResponse>> GetUserDashboard(long userId)
    {
        var dashboard = await _springIntegrationService.GetUserDashboardAsync(userId);
        await _auditLogRepository.AddAsync(new Entities.AuditLog
        {
            EventType = "DASHBOARD_FETCH",
            SourceService = "UserNet",
            EntityId = userId.ToString(),
            EntityType = "User",
            Action = "AGGREGATE",
            Payload = $"Dashboard fetched for user {userId}"
        });

        return Ok(dashboard);
    }

    // Synchronous Feature 2: Seller Reputation Calculator
    [HttpGet("reputation/{userId}")]
    public async Task<ActionResult<SellerReputationResponse>> GetSellerReputation(long userId)
    {
        var reputation = await _springIntegrationService.GetSellerReputationAsync(userId);
        await _auditLogRepository.AddAsync(new Entities.AuditLog
        {
            EventType = "REPUTATION_CALCULATION",
            SourceService = "UserNet",
            EntityId = userId.ToString(),
            EntityType = "User",
            Action = "CALCULATE",
            Payload = $"Reputation calculated for user {userId}"
        });

        return Ok(reputation);
    }

    // Get audit logs
    [HttpGet("audit")]
    public async Task<ActionResult<IEnumerable<Entities.AuditLog>>> GetAuditLogs()
    {
        var logs = await _auditLogRepository.GetAllAsync();
        return Ok(logs);
    }

    [HttpGet("audit/event/{eventType}")]
    public async Task<ActionResult<IEnumerable<Entities.AuditLog>>> GetAuditLogsByEvent(string eventType)
    {
        var logs = await _auditLogRepository.GetByEventTypeAsync(eventType);
        return Ok(logs);
    }
}
